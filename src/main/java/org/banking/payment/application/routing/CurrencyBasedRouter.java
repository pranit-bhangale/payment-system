package org.banking.payment.application.routing;

import org.banking.payment.application.port.GatewayConfigLookup;
import org.banking.payment.application.port.GatewayRoutingStrategy;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.model.RoutingContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;

@Component
@Order(20)
public class CurrencyBasedRouter implements GatewayRoutingStrategy {

    private final GatewayConfigLookup configLookup;

    public CurrencyBasedRouter(GatewayConfigLookup configLookup) {
        this.configLookup = configLookup;
    }

    @Override
    public Optional<GatewayType> selectGateway(RoutingContext context) {
        if (context.currency() == null || context.currency().isBlank()) return Optional.empty();
        String currency = context.currency().trim().toUpperCase(Locale.ROOT);
        for (GatewayType gateway : configLookup.findEnabledOrderedByPriority()) {
            if (configLookup.supportedCurrencies(gateway).contains(currency)) return Optional.of(gateway);
        }
        return Optional.empty();
    }
}
