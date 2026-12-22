package org.banking.payment.application.port;

import org.banking.payment.domain.enums.WebhookEventStatus;
import org.banking.payment.domain.enums.WebhookEventType;
import org.banking.payment.domain.model.NormalizedWebhookEvent;

/**
 * Handles a single normalized webhook event type regardless of which gateway sent it.
 */
public interface WebhookEventHandler {

    WebhookEventType eventType();

    WebhookEventStatus handle(NormalizedWebhookEvent event);
}
