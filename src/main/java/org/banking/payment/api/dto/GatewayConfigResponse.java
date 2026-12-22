package org.banking.payment.api.dto;

import lombok.Builder;
import org.banking.payment.domain.enums.GatewayType;

import java.time.Instant;
import java.util.UUID;

@Builder
public record GatewayConfigResponse(
        UUID id,
        GatewayType gatewayType,
        boolean enabled,
        int priority,
        String supportedCurrencies,
        Instant updatedAt
) {
}
