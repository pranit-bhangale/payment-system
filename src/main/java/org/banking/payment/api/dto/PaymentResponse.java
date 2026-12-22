package org.banking.payment.api.dto;

import lombok.Builder;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.PaymentStatus;

import java.time.Instant;
import java.util.UUID;

@Builder
public record PaymentResponse(
        UUID id,
        String merchantOrderId,
        long amountMinor,
        String currency,
        GatewayType gatewayType,
        String externalOrderId,
        String externalPaymentId,
        String clientSecret,
        PaymentStatus status,
        String failureCode,
        String failureMessage,
        Instant createdAt,
        Instant updatedAt
) {
}
