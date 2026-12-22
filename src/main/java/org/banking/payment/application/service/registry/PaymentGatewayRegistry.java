package org.banking.payment.application.service.registry;

import org.banking.payment.application.port.PaymentGateway;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Factory/Registry that auto-discovers all PaymentGateway beans via Spring DI
 * and resolves the right adapter at runtime in O(1) without if/else chains.
 */
@Component
public class PaymentGatewayRegistry {

    private final Map<GatewayType, PaymentGateway> gateways = new EnumMap<>(GatewayType.class);

    public PaymentGatewayRegistry(List<PaymentGateway> gatewayBeans) {
        for (PaymentGateway gateway : gatewayBeans) {
            PaymentGateway previous = gateways.put(gateway.gatewayType(), gateway);
            if (previous != null) {
                throw new IllegalStateException("Duplicate PaymentGateway registered for " + gateway.gatewayType());
            }
        }
    }

    public PaymentGateway get(GatewayType type) {
        PaymentGateway gateway = gateways.get(type);
        if (gateway == null) {
            throw new GatewayUnavailableException("No payment gateway adapter registered for: " + type);
        }
        return gateway;
    }

    public boolean supports(GatewayType type) {
        return gateways.containsKey(type);
    }
}
