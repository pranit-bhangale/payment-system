package org.banking.payment.application.routing;

import org.banking.payment.application.port.GatewayConfigLookup;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.banking.payment.domain.model.RoutingContext;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CompositeGatewayRouterTest {

    private final GatewayConfigLookup configLookup = new GatewayConfigLookup() {
        @Override
        public boolean isEnabled(GatewayType gatewayType) {
            return true;
        }

        @Override
        public List<GatewayType> findEnabledOrderedByPriority() {
            return List.of(GatewayType.RAZORPAY, GatewayType.STRIPE);
        }

        @Override
        public Set<String> supportedCurrencies(GatewayType gatewayType) {
            return switch (gatewayType) {
                case RAZORPAY -> Set.of("INR");
                case STRIPE -> Set.of("USD", "EUR", "INR");
            };
        }
    };

    private final CompositeGatewayRouter router = new CompositeGatewayRouter(List.of(
            new ExplicitGatewayRouter(configLookup),
            new CurrencyBasedRouter(configLookup),
            new DatabaseDefaultRouter(configLookup)
    ));

    @Test
    void explicitGatewayTakesPrecedence() {
        RoutingContext ctx = new RoutingContext(50000, "INR", "IN", GatewayType.STRIPE, null);
        assertEquals(GatewayType.STRIPE, router.route(ctx));
    }

    @Test
    void routesByCurrencyWhenNoExplicitGateway() {
        assertEquals(GatewayType.RAZORPAY, router.route(new RoutingContext(50000, "INR", "IN", null, null)));
        assertEquals(GatewayType.STRIPE, router.route(new RoutingContext(2500, "USD", "US", null, null)));
    }

    @Test
    void throwsWhenExplicitGatewayIsDisabled() {
        GatewayConfigLookup disabledLookup = new GatewayConfigLookup() {
            @Override
            public boolean isEnabled(GatewayType gatewayType) {
                return false;
            }

            @Override
            public List<GatewayType> findEnabledOrderedByPriority() {
                return List.of();
            }

            @Override
            public Set<String> supportedCurrencies(GatewayType gatewayType) {
                return Set.of();
            }
        };
        CompositeGatewayRouter disabledRouter = new CompositeGatewayRouter(List.of(
                new ExplicitGatewayRouter(disabledLookup)
        ));
        assertThrows(GatewayUnavailableException.class,
                () -> disabledRouter.route(new RoutingContext(1000, "INR", "IN", GatewayType.RAZORPAY, null)));
    }
}
