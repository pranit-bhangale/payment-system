package org.banking.payment.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record RazorpayVerifyPaymentRequest(
        @NotBlank(message = "razorpay_order_id is required")
        @JsonProperty("razorpay_order_id") String razorpayOrderId,
        @NotBlank(message = "razorpay_payment_id is required")
        @JsonProperty("razorpay_payment_id") String razorpayPaymentId,
        @NotBlank(message = "razorpay_signature is required")
        @JsonProperty("razorpay_signature") String razorpaySignature
) {
}
