package org.banking.payment.infrastructure.gateway.stripe;

import org.banking.payment.application.port.WebhookProcessor;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.WebhookEventType;
import org.banking.payment.domain.exception.SignatureVerificationException;
import org.banking.payment.domain.model.NormalizedWebhookEvent;
import org.banking.payment.infrastructure.gateway.HmacSignatureVerifier;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class StripeWebhookProcessor implements WebhookProcessor {

    public static final String SIGNATURE_HEADER = "Stripe-Signature";

    private final StripeProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public StripeWebhookProcessor(StripeProperties properties, ObjectMapper objectMapper, Clock clock) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public GatewayType gatewayType() {
        return GatewayType.STRIPE;
    }

    @Override
    @SuppressWarnings("unchecked")
    public NormalizedWebhookEvent verifyAndParse(byte[] rawBody, Map<String, String> headers) {
        String sigHeader = HmacSignatureVerifier.headerIgnoreCase(headers, SIGNATURE_HEADER);
        if (sigHeader == null || sigHeader.isBlank()) {
            throw new SignatureVerificationException("Missing " + SIGNATURE_HEADER + " header");
        }
        verifySignature(rawBody, sigHeader);
        JsonNode root = objectMapper.readTree(rawBody);
        String externalEventId = root.path("id").asString("");
        String rawEventType = root.path("type").asString("");
        WebhookEventType normalizedType = mapEventType(rawEventType);
        JsonNode objectNode = root.path("data").path("object");
        String objectType = objectNode.path("object").asString("");
        String externalPaymentId = "refund".equals(objectType)
                ? nonBlankOrNull(objectNode.path("payment_intent").asString(null))
                : nonBlankOrNull(objectNode.path("id").asString(null));
        String externalRefundId = "refund".equals(objectType)
                ? nonBlankOrNull(objectNode.path("id").asString(null))
                : null;
        Long amountMinor = objectNode.has("amount") ? objectNode.path("amount").asLong() : null;
        String currency = nonBlankOrNull(objectNode.path("currency").asString(null));
        if (currency != null) currency = currency.toUpperCase(Locale.ROOT);
        JsonNode lastError = objectNode.path("last_payment_error");
        String failureCode = nonBlankOrNull(lastError.path("code").asString(null));
        String failureMessage = nonBlankOrNull(lastError.path("message").asString(null));
        long createdEpoch = root.path("created").asLong(0);
        Instant occurredAt = createdEpoch > 0 ? Instant.ofEpochSecond(createdEpoch) : Instant.now(clock);
        Map<String, Object> rawPayload = objectMapper.convertValue(root, Map.class);
        return NormalizedWebhookEvent.builder()
                .gatewayType(GatewayType.STRIPE)
                .externalEventId(externalEventId)
                .eventType(normalizedType)
                .rawEventType(rawEventType)
                .externalOrderId(externalPaymentId)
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

    private void verifySignature(byte[] rawBody, String headerValue) {
        String timestamp = null;
        List<String> signatures = new ArrayList<>();
        for (String part : headerValue.split(",")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length != 2) continue;
            if ("t".equals(kv[0])) {
                timestamp = kv[1];
            } else if ("v1".equals(kv[0])) {
                signatures.add(kv[1]);
            }
        }
        if (timestamp == null || signatures.isEmpty()) {
            throw new SignatureVerificationException("Malformed Stripe-Signature header");
        }
        long timestampEpoch;
        try {
            timestampEpoch = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new SignatureVerificationException("Invalid Stripe webhook timestamp", e);
        }
        long ageSeconds = Math.abs(clock.instant().getEpochSecond() - timestampEpoch);
        if (ageSeconds > properties.webhookToleranceSeconds()) {
            throw new SignatureVerificationException("Stripe webhook timestamp outside tolerance window");
        }

        byte[] prefix = (timestamp + ".").getBytes(StandardCharsets.UTF_8);
        byte[] signedPayload = new byte[prefix.length + rawBody.length];
        System.arraycopy(prefix, 0, signedPayload, 0, prefix.length);
        System.arraycopy(rawBody, 0, signedPayload, prefix.length, rawBody.length);
        String expected = HmacSignatureVerifier.computeHmacSha256Hex(signedPayload, properties.webhookSecret());
        boolean matched = signatures.stream()
                .anyMatch(sig -> HmacSignatureVerifier.constantTimeEquals(expected, sig));
        if (!matched) {
            throw new SignatureVerificationException("Invalid Stripe webhook signature");
        }
    }

    private WebhookEventType mapEventType(String rawEvent) {
        return switch (rawEvent) {
            case "payment_intent.amount_capturable_updated" -> WebhookEventType.PAYMENT_AUTHORIZED;
            case "payment_intent.succeeded" -> WebhookEventType.PAYMENT_CAPTURED;
            case "payment_intent.payment_failed" -> WebhookEventType.PAYMENT_FAILED;
            case "refund.updated", "charge.refunded" -> WebhookEventType.REFUND_PROCESSED;
            case "refund.failed" -> WebhookEventType.REFUND_FAILED;
            default -> WebhookEventType.UNKNOWN;
        };
    }

    private static String nonBlankOrNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
