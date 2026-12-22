package org.banking.payment.domain.exception;

public class GatewayUnavailableException extends PaymentDomainException {
    public GatewayUnavailableException(String message) {
        super(message);
    }

    public GatewayUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
