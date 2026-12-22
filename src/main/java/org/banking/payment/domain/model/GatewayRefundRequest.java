package org.banking.payment.domain.model;

import lombok.Builder;

import java.util.UUID;

@Builder
public record GatewayRefundRequest(
        UUID refundId,
        UUID paymentId,
        String externalPaymentId,
        long amountMinor,
        String currency,
        String reason
) {
}
