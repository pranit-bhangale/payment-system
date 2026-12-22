package org.banking.payment.api.dto;

import lombok.Builder;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.RefundStatus;

import java.time.Instant;
import java.util.UUID;

@Builder
public record RefundResponse(
        UUID id,
        UUID paymentId,
        long amountMinor,
        String currency,
        GatewayType gatewayType,
        String externalRefundId,
        RefundStatus status,
        Instant createdAt
) {
}
