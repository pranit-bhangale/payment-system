package org.banking.payment.application.service;

import org.banking.payment.api.dto.RazorpayCreateOrderRequest;
import org.banking.payment.api.dto.RazorpayCreateOrderResponse;
import org.banking.payment.api.dto.RazorpayVerifyPaymentRequest;
import org.banking.payment.api.dto.RazorpayVerifyPaymentResponse;
import org.banking.payment.application.service.registry.PaymentGatewayRegistry;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.model.GatewayPaymentRequest;
import org.banking.payment.domain.model.GatewayPaymentResponse;
import org.banking.payment.domain.statemachine.PaymentStateMachine;
import org.banking.payment.infrastructure.gateway.HmacSignatureVerifier;
import org.banking.payment.infrastructure.gateway.razorpay.RazorpayProperties;
import org.banking.payment.infrastructure.persistence.entity.PaymentAttemptEntity;
import org.banking.payment.infrastructure.persistence.entity.PaymentEntity;
import org.banking.payment.infrastructure.persistence.repository.PaymentAttemptRepository;
import org.banking.payment.infrastructure.persistence.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Coordinates Razorpay Standard Web Checkout order creation and signature verification,
 * persisting payment records so the UI stays in complete sync with PostgreSQL.
 */
@Service
public class RazorpayCheckoutService {

    private final PaymentGatewayRegistry gatewayRegistry;
    private final RazorpayProperties properties;
    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final PaymentStateMachine stateMachine;
    private final Clock clock;

    public RazorpayCheckoutService(
            PaymentGatewayRegistry gatewayRegistry,
            RazorpayProperties properties,
            PaymentRepository paymentRepository,
            PaymentAttemptRepository attemptRepository,
            PaymentStateMachine stateMachine,
            Clock clock
    ) {
        this.gatewayRegistry = gatewayRegistry;
        this.properties = properties;
        this.paymentRepository = paymentRepository;
        this.attemptRepository = attemptRepository;
        this.stateMachine = stateMachine;
        this.clock = clock;
    }

    @Transactional
    public RazorpayCreateOrderResponse createOrder(RazorpayCreateOrderRequest request) {
        if (request.amount() < 100) {
            throw new IllegalArgumentException("Minimum amount is 100 paise");
        }
        String currency = (request.currency() == null || request.currency().isBlank())
                ? "INR"
                : request.currency().trim().toUpperCase(Locale.ROOT);
        String receipt = (request.receipt() == null || request.receipt().isBlank())
                ? "rcpt_" + UUID.randomUUID().toString().substring(0, 12)
                : request.receipt().trim();

        Instant now = clock.instant();
        UUID paymentId = UUID.randomUUID();

        PaymentEntity payment = PaymentEntity.builder()
                .id(paymentId)
                .merchantOrderId(receipt)
                .amountMinor(request.amount())
                .currency(currency)
                .country("IN")
                .gatewayType(GatewayType.RAZORPAY)
                .status(PaymentStatus.CREATED)
                .createdAt(now)
                .updatedAt(now)
                .build();
        paymentRepository.save(payment);

        GatewayPaymentResponse gwResponse = gatewayRegistry.get(GatewayType.RAZORPAY)
                .createPayment(GatewayPaymentRequest.builder()
                        .paymentId(paymentId)
                        .merchantOrderId(receipt)
                        .amountMinor(request.amount())
                        .currency(currency)
                        .description("Razorpay Standard Checkout")
                        .metadata(Map.of("receipt", receipt))
                        .build());

        Instant afterGateway = clock.instant();
        PaymentStatus nextStatus = stateMachine.transition(payment.getStatus(), gwResponse.status());
        payment.setStatus(nextStatus);
        payment.setExternalOrderId(gwResponse.externalOrderId());
        payment.setUpdatedAt(afterGateway);
        paymentRepository.save(payment);

        PaymentAttemptEntity attempt = PaymentAttemptEntity.builder()
                .id(UUID.randomUUID())
                .payment(payment)
                .gatewayType(GatewayType.RAZORPAY)
                .externalOrderId(gwResponse.externalOrderId())
                .status(nextStatus)
                .createdAt(afterGateway)
                .updatedAt(afterGateway)
                .build();
        attemptRepository.save(attempt);

        return RazorpayCreateOrderResponse.builder()
                .internalPaymentId(paymentId)
                .orderId(gwResponse.externalOrderId())
                .amount(request.amount())
                .currency(currency)
                .keyId(properties.keyId())
                .build();
    }

    @Transactional
    public RazorpayVerifyPaymentResponse verifyPayment(RazorpayVerifyPaymentRequest request) {
        String signedPayload = request.razorpayOrderId() + "|" + request.razorpayPaymentId();
        String expectedSignature = HmacSignatureVerifier.computeHmacSha256Hex(
                signedPayload.getBytes(StandardCharsets.UTF_8),
                properties.keySecret()
        );

        boolean matched = HmacSignatureVerifier.constantTimeEquals(expectedSignature, request.razorpaySignature());
        if (!matched) {
            return RazorpayVerifyPaymentResponse.builder()
                    .verified(false)
                    .orderId(request.razorpayOrderId())
                    .paymentId(request.razorpayPaymentId())
                    .message("Payment signature mismatch")
                    .build();
        }

        UUID internalPaymentId = null;
        String finalStatus = PaymentStatus.CAPTURED.name();

        Optional<PaymentEntity> optPayment = paymentRepository.findByExternalOrderId(request.razorpayOrderId());
        if (optPayment.isPresent()) {
            PaymentEntity payment = optPayment.get();
            internalPaymentId = payment.getId();
            if (stateMachine.canTransition(payment.getStatus(), PaymentStatus.CAPTURED)) {
                payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.CAPTURED));
                payment.setExternalPaymentId(request.razorpayPaymentId());
                payment.setUpdatedAt(clock.instant());
                paymentRepository.save(payment);
            }
            finalStatus = payment.getStatus().name();
        }

        return RazorpayVerifyPaymentResponse.builder()
                .verified(true)
                .internalPaymentId(internalPaymentId)
                .orderId(request.razorpayOrderId())
                .paymentId(request.razorpayPaymentId())
                .status(finalStatus)
                .message("Payment signature verified successfully")
                .build();
    }
}
