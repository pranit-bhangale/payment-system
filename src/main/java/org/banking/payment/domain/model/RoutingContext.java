package org.banking.payment.domain.model;

import lombok.Builder;
import org.banking.payment.domain.enums.GatewayType;

@Builder
public record RoutingContext(
        long amountMinor,
        String currency,
        String country,
        GatewayType requestedGateway,
        String tenantId
) {
}
