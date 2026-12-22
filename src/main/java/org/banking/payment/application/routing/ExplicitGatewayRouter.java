package org.banking.payment.application.routing;

import org.banking.payment.application.port.GatewayConfigLookup;
import org.banking.payment.application.port.GatewayRoutingStrategy;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.banking.payment.domain.model.RoutingContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(10)
public class ExplicitGatewayRouter implements GatewayRoutingStrategy {

    private final GatewayConfigLookup configLookup;

    public ExplicitGatewayRouter(GatewayConfigLookup configLookup) {
        this.configLookup = configLookup;
    }

    @Override
    public Optional<GatewayType> selectGateway(RoutingContext context) {
        GatewayType requested = context.requestedGateway();
        if (requested == null) return Optional.empty();
        if (!configLookup.isEnabled(requested)) {
            throw new GatewayUnavailableException("Requested gateway is currently disabled: " + requested);
        }
        return Optional.of(requested);
    }
}
