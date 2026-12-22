package org.banking.payment.domain.enums;

public enum WebhookEventType {
    PAYMENT_AUTHORIZED,
    PAYMENT_CAPTURED,
    PAYMENT_FAILED,
    REFUND_PROCESSED,
    REFUND_FAILED,
    UNKNOWN
}
