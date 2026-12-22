package org.banking.payment.application.routing;

import org.banking.payment.application.port.GatewayRoutingStrategy;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.banking.payment.domain.model.RoutingContext;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Chain of Responsibility coordinator that walks ordered GatewayRoutingStrategy beans
 * until one selects an active gateway.
 */
@Service
public class CompositeGatewayRouter {

    private final List<GatewayRoutingStrategy> strategies;

    public CompositeGatewayRouter(List<GatewayRoutingStrategy> strategies) {
        this.strategies = strategies;
    }

    public GatewayType route(RoutingContext context) {
        for (GatewayRoutingStrategy strategy : strategies) {
            Optional<GatewayType> selected = strategy.selectGateway(context);
            if (selected.isPresent()) return selected.get();
        }
        throw new GatewayUnavailableException(
                "No enabled payment gateway available for currency=" + context.currency()
        );
    }
}
