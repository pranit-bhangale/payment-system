package org.banking.payment.api.dto;

import jakarta.validation.constraints.Min;

public record RefundRequest(
        @Min(1) Long amountMinor,
        String reason
) {
}
