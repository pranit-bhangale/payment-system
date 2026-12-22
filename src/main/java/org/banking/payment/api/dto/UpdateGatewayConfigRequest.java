package org.banking.payment.api.dto;

import jakarta.validation.constraints.Min;

public record UpdateGatewayConfigRequest(
        Boolean enabled,
        @Min(0) Integer priority,
        String supportedCurrencies
) {
}
