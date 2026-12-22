package org.banking.payment.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.util.UUID;

/**
 * Exposes only the public key_id for Razorpay Checkout modal; never exposes key_secret.
 */
@Builder
public record RazorpayCreateOrderResponse(
        @JsonProperty("internal_payment_id") UUID internalPaymentId,
        @JsonProperty("order_id") String orderId,
        long amount,
        String currency,
        @JsonProperty("key_id") String keyId
) {
}
