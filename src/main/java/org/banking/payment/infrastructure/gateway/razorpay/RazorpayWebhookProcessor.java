package org.banking.payment.infrastructure.gateway.razorpay;

import org.banking.payment.application.port.WebhookProcessor;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.WebhookEventType;
import org.banking.payment.domain.exception.SignatureVerificationException;
import org.banking.payment.domain.model.NormalizedWebhookEvent;
import org.banking.payment.infrastructure.gateway.HmacSignatureVerifier;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.Map;

@Component
public class RazorpayWebhookProcessor implements WebhookProcessor {

    public static final String SIGNATURE_HEADER = "X-Razorpay-Signature";
    public static final String EVENT_ID_HEADER = "X-Razorpay-Event-Id";

    private final RazorpayProperties properties;
    private final ObjectMapper objectMapper;

    public RazorpayWebhookProcessor(RazorpayProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public GatewayType gatewayType() {
        return GatewayType.RAZORPAY;
    }

    @Override
    @SuppressWarnings("unchecked")
    public NormalizedWebhookEvent verifyAndParse(byte[] rawBody, Map<String, String> headers) {
        String signature = HmacSignatureVerifier.headerIgnoreCase(headers, SIGNATURE_HEADER);
        if (signature == null || signature.isBlank()) {
            throw new SignatureVerificationException("Missing " + SIGNATURE_HEADER + " header");
        }
        String expected = HmacSignatureVerifier.computeHmacSha256Hex(rawBody, properties.webhookSecret());
        if (!HmacSignatureVerifier.constantTimeEquals(expected, signature)) {
            throw new SignatureVerificationException("Invalid Razorpay webhook signature");
        }
        JsonNode root = objectMapper.readTree(rawBody);
        String rawEventType = root.path("event").asString("");
        WebhookEventType normalizedType = mapEventType(rawEventType);
        JsonNode paymentEntity = root.path("payload").path("payment").path("entity");
        JsonNode refundEntity = root.path("payload").path("refund").path("entity");

        String externalEventId = HmacSignatureVerifier.headerIgnoreCase(headers, EVENT_ID_HEADER);
        if (externalEventId == null || externalEventId.isBlank()) {
            String entityId = paymentEntity.path("id").asString(refundEntity.path("id").asString("unknown"));
            externalEventId = rawEventType + ":" + entityId + ":" + root.path("created_at").asString("0");
        }
        String externalPaymentId = nonBlankOrNull(
                paymentEntity.path("id").asString(refundEntity.path("payment_id").asString(null)));
        String externalOrderId = nonBlankOrNull(paymentEntity.path("order_id").asString(null));
        String externalRefundId = nonBlankOrNull(refundEntity.path("id").asString(null));
        Long amountMinor = paymentEntity.has("amount") ? paymentEntity.path("amount").asLong()
                : refundEntity.has("amount") ? refundEntity.path("amount").asLong() : null;
        String currency = nonBlankOrNull(paymentEntity.path("currency").asString(
                refundEntity.path("currency").asString(null)));
        String failureCode = nonBlankOrNull(paymentEntity.path("error_code").asString(null));
        String failureMessage = nonBlankOrNull(paymentEntity.path("error_description").asString(null));
        long createdAtEpoch = root.path("created_at").asLong(0);
        Instant occurredAt = createdAtEpoch > 0 ? Instant.ofEpochSecond(createdAtEpoch) : Instant.now();
        Map<String, Object> rawPayload = objectMapper.convertValue(root, Map.class);
        return NormalizedWebhookEvent.builder()
                .gatewayType(GatewayType.RAZORPAY)
                .externalEventId(externalEventId)
                .eventType(normalizedType)
                .rawEventType(rawEventType)
                .externalOrderId(externalOrderId)
                .externalPaymentId(externalPaymentId)
                .externalRefundId(externalRefundId)
                .amountMinor(amountMinor)
                .currency(currency)
                .failureCode(failureCode)
                .failureMessage(failureMessage)
                .occurredAt(occurredAt)
                .rawPayload(rawPayload)
                .build();
    }

    private WebhookEventType mapEventType(String rawEvent) {
        return switch (rawEvent) {
            case "payment.authorized" -> WebhookEventType.PAYMENT_AUTHORIZED;
            case "payment.captured" -> WebhookEventType.PAYMENT_CAPTURED;
            case "payment.failed" -> WebhookEventType.PAYMENT_FAILED;
            case "refund.processed" -> WebhookEventType.REFUND_PROCESSED;
            case "refund.failed" -> WebhookEventType.REFUND_FAILED;
            default -> WebhookEventType.UNKNOWN;
        };
    }

    private static String nonBlankOrNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
