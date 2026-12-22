package org.banking.payment.domain.exception;

public class ResourceNotFoundException extends PaymentDomainException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
