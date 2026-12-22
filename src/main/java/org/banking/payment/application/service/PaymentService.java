package org.banking.payment.application.service;

import org.banking.payment.api.dto.CreatePaymentRequest;
import org.banking.payment.api.dto.PaymentResponse;
import org.banking.payment.api.dto.RefundRequest;
import org.banking.payment.api.dto.RefundResponse;
import org.banking.payment.application.port.PaymentGateway;
import org.banking.payment.application.routing.CompositeGatewayRouter;
import org.banking.payment.application.service.registry.PaymentGatewayRegistry;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.enums.RefundStatus;
import org.banking.payment.domain.exception.ResourceNotFoundException;
import org.banking.payment.domain.model.GatewayPaymentRequest;
import org.banking.payment.domain.model.GatewayPaymentResponse;
import org.banking.payment.domain.model.GatewayRefundRequest;
import org.banking.payment.domain.model.GatewayRefundResponse;
import org.banking.payment.domain.model.RoutingContext;
import org.banking.payment.domain.statemachine.PaymentStateMachine;
import org.banking.payment.infrastructure.persistence.entity.PaymentAttemptEntity;
import org.banking.payment.infrastructure.persistence.entity.PaymentEntity;
import org.banking.payment.infrastructure.persistence.entity.RefundEntity;
import org.banking.payment.infrastructure.persistence.repository.PaymentAttemptRepository;
import org.banking.payment.infrastructure.persistence.repository.PaymentRepository;
import org.banking.payment.infrastructure.persistence.repository.RefundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final CompositeGatewayRouter router;
    private final PaymentGatewayRegistry gatewayRegistry;
    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final RefundRepository refundRepository;
    private final PaymentStateMachine stateMachine;
    private final IdempotencyService idempotencyService;
    private final Clock clock;

    public PaymentService(
            CompositeGatewayRouter router,
            PaymentGatewayRegistry gatewayRegistry,
            PaymentRepository paymentRepository,
            PaymentAttemptRepository attemptRepository,
            RefundRepository refundRepository,
            PaymentStateMachine stateMachine,
            IdempotencyService idempotencyService,
            Clock clock
    ) {
        this.router = router;
        this.gatewayRegistry = gatewayRegistry;
        this.paymentRepository = paymentRepository;
        this.attemptRepository = attemptRepository;
        this.refundRepository = refundRepository;
        this.stateMachine = stateMachine;
        this.idempotencyService = idempotencyService;
        this.clock = clock;
    }

    @Transactional
    public PaymentResponse createPayment(CreatePaymentRequest request, String idempotencyKey) {
        Optional<PaymentResponse> cached = idempotencyService.findCachedResponse(
                idempotencyKey, request, PaymentResponse.class);
        if (cached.isPresent()) {
            return cached.get();
        }

        String currency = request.currency().trim().toUpperCase(Locale.ROOT);
        GatewayType selectedGateway = router.route(RoutingContext.builder()
                .amountMinor(request.amountMinor())
                .currency(currency)
                .country(request.country())
                .requestedGateway(request.gateway())
                .tenantId(request.tenantId())
                .build());

        Instant now = clock.instant();
        UUID paymentId = UUID.randomUUID();

        PaymentEntity payment = PaymentEntity.builder()
                .id(paymentId)
                .merchantOrderId(request.merchantOrderId())
                .amountMinor(request.amountMinor())
                .currency(currency)
                .country(request.country())
                .tenantId(request.tenantId())
                .gatewayType(selectedGateway)
                .status(PaymentStatus.CREATED)
                .createdAt(now)
                .updatedAt(now)
                .build();
        paymentRepository.save(payment);

        PaymentGateway gateway = gatewayRegistry.get(selectedGateway);
        GatewayPaymentResponse gwResponse = gateway.createPayment(GatewayPaymentRequest.builder()
                .paymentId(paymentId)
                .merchantOrderId(request.merchantOrderId())
                .amountMinor(request.amountMinor())
                .currency(currency)
                .description(request.description())
                .metadata(request.metadata() == null ? Map.of() : request.metadata())
                .build());

        Instant afterGateway = clock.instant();
        PaymentStatus nextStatus = stateMachine.transition(payment.getStatus(), gwResponse.status());
        payment.setStatus(nextStatus);
        payment.setExternalOrderId(gwResponse.externalOrderId());
        payment.setExternalPaymentId(gwResponse.externalPaymentId());
        payment.setUpdatedAt(afterGateway);
        paymentRepository.save(payment);

        PaymentAttemptEntity attempt = PaymentAttemptEntity.builder()
                .id(UUID.randomUUID())
                .payment(payment)
                .gatewayType(selectedGateway)
                .externalOrderId(gwResponse.externalOrderId())
                .status(nextStatus)
                .createdAt(afterGateway)
                .updatedAt(afterGateway)
                .build();
        attemptRepository.save(attempt);

        // clientSecret is a transient SDK checkout token — returned to caller, not persisted.
        PaymentResponse response = toResponse(payment, gwResponse.clientSecret());
        idempotencyService.storeResponse(idempotencyKey, request, 201, response);
        return response;
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> listRecentPayments() {
        return paymentRepository.findTop20ByOrderByCreatedAtDesc().stream()
                .map(p -> toResponse(p, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(UUID paymentId) {
        PaymentEntity payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        return toResponse(payment, null);
    }

    @Transactional
    public RefundResponse refund(UUID paymentId, RefundRequest request) {
        PaymentEntity payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        long refundAmount = request.amountMinor() != null ? request.amountMinor() : payment.getAmountMinor();
        if (refundAmount <= 0 || refundAmount > payment.getAmountMinor()) {
            throw new IllegalArgumentException("Refund amount must be between 1 and " + payment.getAmountMinor());
        }

        payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.REFUND_PENDING));
        payment.setUpdatedAt(clock.instant());
        paymentRepository.save(payment);

        UUID refundId = UUID.randomUUID();
        PaymentGateway gateway = gatewayRegistry.get(payment.getGatewayType());
        GatewayRefundResponse gwRefund = gateway.refund(GatewayRefundRequest.builder()
                .refundId(refundId)
                .paymentId(payment.getId())
                .externalPaymentId(payment.getExternalPaymentId())
                .amountMinor(refundAmount)
                .currency(payment.getCurrency())
                .reason(request.reason())
                .build());

        Instant now = clock.instant();
        RefundEntity refund = RefundEntity.builder()
                .id(refundId)
                .payment(payment)
                .amountMinor(refundAmount)
                .externalRefundId(gwRefund.externalRefundId())
                .reason(request.reason())
                .status(gwRefund.status())
                .createdAt(now)
                .updatedAt(now)
                .build();
        refundRepository.save(refund);

        if (gwRefund.status() == RefundStatus.SUCCEEDED) {
            payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.REFUNDED));
            payment.setUpdatedAt(clock.instant());
            paymentRepository.save(payment);
        } else if (gwRefund.status() == RefundStatus.FAILED) {
            payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.CAPTURED));
            payment.setUpdatedAt(clock.instant());
            paymentRepository.save(payment);
        }

        return RefundResponse.builder()
                .id(refund.getId())
                .paymentId(payment.getId())
                .amountMinor(refund.getAmountMinor())
                .currency(payment.getCurrency())
                .gatewayType(payment.getGatewayType())
                .externalRefundId(refund.getExternalRefundId())
                .status(refund.getStatus())
                .createdAt(refund.getCreatedAt())
                .build();
    }

    private PaymentResponse toResponse(PaymentEntity payment, String clientSecret) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .merchantOrderId(payment.getMerchantOrderId())
                .amountMinor(payment.getAmountMinor())
                .currency(payment.getCurrency())
                .gatewayType(payment.getGatewayType())
                .externalOrderId(payment.getExternalOrderId())
                .externalPaymentId(payment.getExternalPaymentId())
                .clientSecret(clientSecret)
                .status(payment.getStatus())
                .failureCode(payment.getFailureCode())
                .failureMessage(payment.getFailureMessage())
                .createdAt(payment.getCreatedAt())
                .updatedAt(payment.getUpdatedAt())
                .build();
    }
}
