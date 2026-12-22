package org.banking.payment.infrastructure.gateway.stripe;

import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.WebhookEventType;
import org.banking.payment.domain.exception.SignatureVerificationException;
import org.banking.payment.domain.model.NormalizedWebhookEvent;
import org.banking.payment.infrastructure.gateway.HmacSignatureVerifier;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StripeWebhookProcessorTest {

    private static final String SECRET = "whsec_test_secret";
    private static final Instant NOW = Instant.ofEpochSecond(1_700_000_000L);

    private final StripeWebhookProcessor processor = new StripeWebhookProcessor(
            new StripeProperties(true, "https://api.stripe.com/v1", "sk_test", SECRET, 300),
            new ObjectMapper(),
            Clock.fixed(NOW, ZoneOffset.UTC)
    );

    @Test
    void verifiesValidStripeSignatureAndNormalizesEvent() {
        String payload = """
                {
                  "id": "evt_stripe_1",
                  "type": "payment_intent.succeeded",
                  "created": 1700000000,
                  "data": {
                    "object": {
                      "id": "pi_789",
                      "object": "payment_intent",
                      "amount": 2500,
                      "currency": "usd"
                    }
                  }
                }
                """;
        byte[] rawBody = payload.getBytes(StandardCharsets.UTF_8);
        String timestamp = String.valueOf(NOW.getEpochSecond());
        String sig = HmacSignatureVerifier.computeHmacSha256Hex(
                (timestamp + "." + payload).getBytes(StandardCharsets.UTF_8), SECRET);

        NormalizedWebhookEvent event = processor.verifyAndParse(rawBody, Map.of(
                StripeWebhookProcessor.SIGNATURE_HEADER, "t=" + timestamp + ",v1=" + sig
        ));

        assertEquals(GatewayType.STRIPE, event.gatewayType());
        assertEquals("evt_stripe_1", event.externalEventId());
        assertEquals(WebhookEventType.PAYMENT_CAPTURED, event.eventType());
        assertEquals("pi_789", event.externalPaymentId());
        assertEquals(2500L, event.amountMinor());
        assertEquals("USD", event.currency());
    }

    @Test
    void rejectsExpiredTimestampOutsideTolerance() {
        String payload = "{\"id\":\"evt_old\",\"type\":\"payment_intent.succeeded\"}";
        byte[] rawBody = payload.getBytes(StandardCharsets.UTF_8);
        String oldTimestamp = String.valueOf(NOW.getEpochSecond() - 600);
        String sig = HmacSignatureVerifier.computeHmacSha256Hex(
                (oldTimestamp + "." + payload).getBytes(StandardCharsets.UTF_8), SECRET);

        assertThrows(SignatureVerificationException.class,
                () -> processor.verifyAndParse(rawBody, Map.of(
                        StripeWebhookProcessor.SIGNATURE_HEADER, "t=" + oldTimestamp + ",v1=" + sig
                )));
    }
}
