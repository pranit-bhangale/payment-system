package org.banking.payment.domain.model;

import lombok.Builder;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.PaymentStatus;

import java.util.Map;

@Builder
public record GatewayPaymentResponse(
        GatewayType gatewayType,
        String externalOrderId,
        String externalPaymentId,
        String clientSecret,
        PaymentStatus status,
        Map<String, Object> rawResponse
) {
}
