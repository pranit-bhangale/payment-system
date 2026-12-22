package org.banking.payment.api.dto;

import lombok.Builder;

import java.time.Instant;

@Builder
public record ApiError(
        String code,
        String message,
        Instant timestamp
) {
}
