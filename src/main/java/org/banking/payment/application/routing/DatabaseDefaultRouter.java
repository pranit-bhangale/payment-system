package org.banking.payment.application.routing;

import org.banking.payment.application.port.GatewayConfigLookup;
import org.banking.payment.application.port.GatewayRoutingStrategy;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.model.RoutingContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@Order(30)
public class DatabaseDefaultRouter implements GatewayRoutingStrategy {

    private final GatewayConfigLookup configLookup;

    public DatabaseDefaultRouter(GatewayConfigLookup configLookup) {
        this.configLookup = configLookup;
    }

    @Override
    public Optional<GatewayType> selectGateway(RoutingContext context) {
        List<GatewayType> enabled = configLookup.findEnabledOrderedByPriority();
        return enabled.isEmpty() ? Optional.empty() : Optional.of(enabled.getFirst());
    }
}
