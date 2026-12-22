package org.banking.payment.domain.exception;

public class SignatureVerificationException extends PaymentDomainException {
    public SignatureVerificationException(String message) {
        super(message);
    }

    public SignatureVerificationException(String message, Throwable cause) {
        super(message, cause);
    }
}
