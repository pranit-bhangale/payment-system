package org.banking.payment.domain.exception;

import org.banking.payment.domain.enums.PaymentStatus;

public class InvalidStateTransitionException extends PaymentDomainException {
    public InvalidStateTransitionException(PaymentStatus from, PaymentStatus to) {
        super("Invalid payment state transition from " + from + " to " + to);
    }
}
