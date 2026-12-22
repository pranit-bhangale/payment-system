package org.banking.payment.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record RazorpayCreateOrderRequest(
        @Min(value = 100, message = "Minimum amount is 100 paise") long amount,
        @Size(min = 3, max = 3) String currency,
        @Size(max = 40) String receipt
) {
}
