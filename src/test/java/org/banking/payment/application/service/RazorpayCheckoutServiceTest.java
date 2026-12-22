package org.banking.payment.application.service;

import org.banking.payment.api.dto.RazorpayCreateOrderRequest;
import org.banking.payment.api.dto.RazorpayCreateOrderResponse;
import org.banking.payment.api.dto.RazorpayVerifyPaymentRequest;
import org.banking.payment.api.dto.RazorpayVerifyPaymentResponse;
import org.banking.payment.application.port.PaymentGateway;
import org.banking.payment.application.service.registry.PaymentGatewayRegistry;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.model.GatewayPaymentRequest;
import org.banking.payment.domain.model.GatewayPaymentResponse;
import org.banking.payment.domain.model.GatewayRefundRequest;
import org.banking.payment.domain.model.GatewayRefundResponse;
import org.banking.payment.domain.statemachine.PaymentStateMachine;
import org.banking.payment.infrastructure.gateway.HmacSignatureVerifier;
import org.banking.payment.infrastructure.gateway.razorpay.RazorpayProperties;
import org.banking.payment.infrastructure.persistence.repository.PaymentAttemptRepository;
import org.banking.payment.infrastructure.persistence.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class RazorpayCheckoutServiceTest {

    private static final String KEY_ID = "rzp_test_key";
    private static final String KEY_SECRET = "rzp_test_secret";

    private final PaymentRepository paymentRepository = Mockito.mock(PaymentRepository.class);
    private final PaymentAttemptRepository attemptRepository = Mockito.mock(PaymentAttemptRepository.class);
    private final RazorpayCheckoutService service = new RazorpayCheckoutService(
            new PaymentGatewayRegistry(List.of(stubRazorpayGateway())),
            new RazorpayProperties(true, "https://api.razorpay.com/v1", KEY_ID, KEY_SECRET, "wh_sec"),
            paymentRepository,
            attemptRepository,
            new PaymentStateMachine(),
            Clock.fixed(Instant.ofEpochSecond(1_700_000_000L), ZoneOffset.UTC)
    );

    @Test
    void createsOrderPersistsPaymentAndReturnsOnlyPublicKeyId() {
        RazorpayCreateOrderResponse response = service.createOrder(
                new RazorpayCreateOrderRequest(50000, "INR", "rcpt_1"));

        assertNotNull(response.internalPaymentId());
        assertEquals("order_rzp_123", response.orderId());
        assertEquals(50000, response.amount());
        assertEquals("INR", response.currency());
        assertEquals(KEY_ID, response.keyId());
    }

    @Test
    void rejectsAmountBelowMinimum() {
        assertThrows(IllegalArgumentException.class,
                () -> service.createOrder(new RazorpayCreateOrderRequest(99, "INR", "rcpt_small")));
    }

    @Test
    void verifiesValidSignature() {
        when(paymentRepository.findByExternalOrderId("order_123")).thenReturn(Optional.empty());
        String sig = HmacSignatureVerifier.computeHmacSha256Hex(
                "order_123|pay_456".getBytes(StandardCharsets.UTF_8), KEY_SECRET);

        RazorpayVerifyPaymentResponse response = service.verifyPayment(
                new RazorpayVerifyPaymentRequest("order_123", "pay_456", sig));

        assertTrue(response.verified());
        assertEquals("order_123", response.orderId());
        assertEquals("pay_456", response.paymentId());
        assertEquals("CAPTURED", response.status());
    }

    @Test
    void rejectsMismatchedSignature() {
        RazorpayVerifyPaymentResponse response = service.verifyPayment(
                new RazorpayVerifyPaymentRequest("order_123", "pay_456", "bad_signature"));

        assertFalse(response.verified());
    }

    private PaymentGateway stubRazorpayGateway() {
        return new PaymentGateway() {
            @Override
            public GatewayType gatewayType() {
                return GatewayType.RAZORPAY;
            }

            @Override
            public GatewayPaymentResponse createPayment(GatewayPaymentRequest request) {
                return GatewayPaymentResponse.builder()
                        .gatewayType(GatewayType.RAZORPAY)
                        .externalOrderId("order_rzp_123")
                        .status(PaymentStatus.PENDING)
                        .rawResponse(Map.of("id", "order_rzp_123"))
                        .build();
            }

            @Override
            public GatewayRefundResponse refund(GatewayRefundRequest request) {
                throw new UnsupportedOperationException();
            }
        };
    }
}
