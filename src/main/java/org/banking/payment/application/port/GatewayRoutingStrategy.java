package org.banking.payment.application.port;

import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.model.RoutingContext;

import java.util.Optional;

/**
 * Chainable strategy for resolving the target gateway at runtime.
 */
public interface GatewayRoutingStrategy {

    Optional<GatewayType> selectGateway(RoutingContext context);
}
