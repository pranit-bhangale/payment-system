package org.banking.payment.domain.model;

import lombok.Builder;

import java.util.Map;
import java.util.UUID;

@Builder
public record GatewayPaymentRequest(
        UUID paymentId,
        String merchantOrderId,
        long amountMinor,
        String currency,
        String description,
        Map<String, String> metadata
) {
}
