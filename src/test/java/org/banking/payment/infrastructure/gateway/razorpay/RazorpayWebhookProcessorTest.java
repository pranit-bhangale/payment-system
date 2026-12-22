package org.banking.payment.infrastructure.gateway.razorpay;

import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.WebhookEventType;
import org.banking.payment.domain.exception.SignatureVerificationException;
import org.banking.payment.domain.model.NormalizedWebhookEvent;
import org.banking.payment.infrastructure.gateway.HmacSignatureVerifier;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RazorpayWebhookProcessorTest {

    private static final String SECRET = "rzp_test_webhook_secret";

    private final RazorpayWebhookProcessor processor = new RazorpayWebhookProcessor(
            new RazorpayProperties(true, "https://api.razorpay.com/v1", "key", "secret", SECRET),
            new ObjectMapper()
    );

    @Test
    void verifiesValidSignatureAndNormalizesCapturedEvent() {
        String payload = """
                {
                  "event": "payment.captured",
                  "created_at": 1700000000,
                  "payload": {
                    "payment": {
                      "entity": {
                        "id": "pay_123",
                        "order_id": "order_456",
                        "amount": 50000,
                        "currency": "INR"
                      }
                    }
                  }
                }
                """;
        byte[] rawBody = payload.getBytes(StandardCharsets.UTF_8);
        String signature = HmacSignatureVerifier.computeHmacSha256Hex(rawBody, SECRET);

        NormalizedWebhookEvent event = processor.verifyAndParse(rawBody, Map.of(
                RazorpayWebhookProcessor.SIGNATURE_HEADER, signature,
                RazorpayWebhookProcessor.EVENT_ID_HEADER, "evt_rzp_1"
        ));

        assertEquals(GatewayType.RAZORPAY, event.gatewayType());
        assertEquals("evt_rzp_1", event.externalEventId());
        assertEquals(WebhookEventType.PAYMENT_CAPTURED, event.eventType());
        assertEquals("order_456", event.externalOrderId());
        assertEquals("pay_123", event.externalPaymentId());
        assertEquals(50000L, event.amountMinor());
        assertEquals("INR", event.currency());
    }

    @Test
    void rejectsTamperedPayloadSignature() {
        byte[] rawBody = "{\"event\":\"payment.captured\"}".getBytes(StandardCharsets.UTF_8);
        assertThrows(SignatureVerificationException.class,
                () -> processor.verifyAndParse(rawBody, Map.of(
                        RazorpayWebhookProcessor.SIGNATURE_HEADER, "deadbeef"
                )));
    }
}
