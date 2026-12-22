package org.banking.payment.application.webhook.handlers;

import org.banking.payment.application.port.WebhookEventHandler;
import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.enums.WebhookEventStatus;
import org.banking.payment.domain.enums.WebhookEventType;
import org.banking.payment.domain.model.NormalizedWebhookEvent;
import org.springframework.stereotype.Component;

@Component
public class PaymentFailedHandler implements WebhookEventHandler {

    private final PaymentWebhookSupport support;

    public PaymentFailedHandler(PaymentWebhookSupport support) {
        this.support = support;
    }

    @Override
    public WebhookEventType eventType() {
        return WebhookEventType.PAYMENT_FAILED;
    }

    @Override
    public WebhookEventStatus handle(NormalizedWebhookEvent event) {
        return support.applyPaymentTransition(event, PaymentStatus.FAILED, "payment.failed");
    }
}
