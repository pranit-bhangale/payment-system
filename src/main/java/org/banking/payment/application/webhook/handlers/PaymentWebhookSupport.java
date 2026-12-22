package org.banking.payment.application.webhook.handlers;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.enums.WebhookEventStatus;
import org.banking.payment.domain.model.NormalizedWebhookEvent;
import org.banking.payment.domain.statemachine.PaymentStateMachine;
import org.banking.payment.infrastructure.outbox.OutboxEventWriter;
import org.banking.payment.infrastructure.persistence.entity.PaymentEntity;
import org.banking.payment.infrastructure.persistence.repository.PaymentRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentWebhookSupport {

    private final PaymentRepository paymentRepository;
    private final PaymentStateMachine stateMachine;
    private final OutboxEventWriter outboxEventWriter;
    private final Clock clock;

    Optional<PaymentEntity> findPayment(NormalizedWebhookEvent event) {
        if (event.externalPaymentId() != null) {
            Optional<PaymentEntity> byPayment = paymentRepository.findByExternalPaymentId(event.externalPaymentId());
            if (byPayment.isPresent()) return byPayment;
        }
        if (event.externalOrderId() != null) {
            return paymentRepository.findByExternalOrderId(event.externalOrderId());
        }
        return Optional.empty();
    }

    WebhookEventStatus applyPaymentTransition(NormalizedWebhookEvent event, PaymentStatus targetStatus, String outboxEventType) {
        Optional<PaymentEntity> optionalPayment = findPayment(event);
        if (optionalPayment.isEmpty()) {
            log.warn("Payment not found for webhook event {} (orderId={}, paymentId={})",
                    event.externalEventId(), event.externalOrderId(), event.externalPaymentId());
            return WebhookEventStatus.IGNORED;
        }
        PaymentEntity payment = optionalPayment.get();
        if (stateMachine.isStaleOrDuplicate(payment.getStatus(), targetStatus)) {
            log.info("Ignoring stale/duplicate webhook {} for payment {} (current={}, incoming={})",
                    event.externalEventId(), payment.getId(), payment.getStatus(), targetStatus);
            return WebhookEventStatus.IGNORED;
        }
        PaymentStatus next = stateMachine.transition(payment.getStatus(), targetStatus);
        payment.setStatus(next);
        if (event.externalPaymentId() != null && payment.getExternalPaymentId() == null) {
            payment.setExternalPaymentId(event.externalPaymentId());
        }
        if (targetStatus == PaymentStatus.FAILED) {
            payment.setFailureCode(event.failureCode());
            payment.setFailureMessage(event.failureMessage());
        }
        payment.setUpdatedAt(clock.instant());
        paymentRepository.save(payment);

        outboxEventWriter.enqueue("PAYMENT", payment.getId(), outboxEventType, Map.of(
                "paymentId", payment.getId().toString(),
                "merchantOrderId", payment.getMerchantOrderId(),
                "gateway", payment.getGatewayType().name(),
                "status", next.name(),
                "amountMinor", payment.getAmountMinor(),
                "currency", payment.getCurrency()
        ));
        return WebhookEventStatus.PROCESSED;
    }
}
