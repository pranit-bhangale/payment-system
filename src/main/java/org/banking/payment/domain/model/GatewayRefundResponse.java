package org.banking.payment.domain.model;

import lombok.Builder;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.RefundStatus;

@Builder
public record GatewayRefundResponse(
        GatewayType gatewayType,
        String externalRefundId,
        RefundStatus status
) {
}
