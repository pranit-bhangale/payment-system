package org.banking.payment.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.banking.payment.domain.enums.GatewayType;

import java.util.Map;

public record CreatePaymentRequest(
        @NotBlank @Size(max = 128) String merchantOrderId,
        @Min(1) long amountMinor,
        @NotBlank @Size(min = 3, max = 3) String currency,
        @Size(min = 2, max = 2) String country,
        GatewayType gateway,
        @Size(max = 64) String tenantId,
        String description,
        Map<String, String> metadata
) {
}
