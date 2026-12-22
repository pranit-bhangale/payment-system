package org.banking.payment.application.webhook.handlers;

import lombok.RequiredArgsConstructor;
import org.banking.payment.application.port.WebhookEventHandler;
import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.enums.RefundStatus;
import org.banking.payment.domain.enums.WebhookEventStatus;
import org.banking.payment.domain.enums.WebhookEventType;
import org.banking.payment.domain.model.NormalizedWebhookEvent;
import org.banking.payment.domain.statemachine.PaymentStateMachine;
import org.banking.payment.infrastructure.outbox.OutboxEventWriter;
import org.banking.payment.infrastructure.persistence.entity.PaymentEntity;
import org.banking.payment.infrastructure.persistence.entity.RefundEntity;
import org.banking.payment.infrastructure.persistence.repository.PaymentRepository;
import org.banking.payment.infrastructure.persistence.repository.RefundRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class RefundProcessedHandler implements WebhookEventHandler {

    private final RefundRepository refundRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentStateMachine stateMachine;
    private final OutboxEventWriter outboxEventWriter;
    private final Clock clock;

    @Override
    public WebhookEventType eventType() {
        return WebhookEventType.REFUND_PROCESSED;
    }

    @Override
    public WebhookEventStatus handle(NormalizedWebhookEvent event) {
        if (event.externalRefundId() == null) return WebhookEventStatus.IGNORED;
        Optional<RefundEntity> optRefund = refundRepository.findByExternalRefundId(event.externalRefundId());
        if (optRefund.isEmpty()) return WebhookEventStatus.IGNORED;
        RefundEntity refund = optRefund.get();
        if (refund.getStatus() == RefundStatus.SUCCEEDED) return WebhookEventStatus.IGNORED;
        refund.setStatus(RefundStatus.SUCCEEDED);
        refund.setUpdatedAt(clock.instant());
        refundRepository.save(refund);

        markPaymentRefunded(refund.getPayment(), refund);
        return WebhookEventStatus.PROCESSED;
    }

    private void markPaymentRefunded(PaymentEntity payment, RefundEntity refund) {
        if (stateMachine.canTransition(payment.getStatus(), PaymentStatus.REFUNDED)) {
            payment.setStatus(stateMachine.transition(payment.getStatus(), PaymentStatus.REFUNDED));
            payment.setUpdatedAt(clock.instant());
            paymentRepository.save(payment);
            outboxEventWriter.enqueue("PAYMENT", payment.getId(), "payment.refunded", Map.of(
                    "paymentId", payment.getId().toString(),
                    "refundId", refund.getId().toString(),
                    "amountMinor", refund.getAmountMinor(),
                    "currency", payment.getCurrency()
            ));
        }
    }
}
