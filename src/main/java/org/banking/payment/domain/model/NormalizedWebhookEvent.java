package org.banking.payment.domain.model;

import lombok.Builder;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.WebhookEventType;

import java.time.Instant;
import java.util.Map;

@Builder
public record NormalizedWebhookEvent(
        GatewayType gatewayType,
        String externalEventId,
        WebhookEventType eventType,
        String rawEventType,
        String externalOrderId,
        String externalPaymentId,
        String externalRefundId,
        Long amountMinor,
        String currency,
        String failureCode,
        String failureMessage,
        Instant occurredAt,
        Map<String, Object> rawPayload
) {
}
