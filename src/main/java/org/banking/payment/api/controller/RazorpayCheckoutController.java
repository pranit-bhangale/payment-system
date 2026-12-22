package org.banking.payment.api.controller;

import jakarta.validation.Valid;
import org.banking.payment.api.dto.ApiError;
import org.banking.payment.api.dto.RazorpayCreateOrderRequest;
import org.banking.payment.api.dto.RazorpayCreateOrderResponse;
import org.banking.payment.api.dto.RazorpayVerifyPaymentRequest;
import org.banking.payment.api.dto.RazorpayVerifyPaymentResponse;
import org.banking.payment.application.service.RazorpayCheckoutService;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;

import java.time.Instant;

/**
 * Razorpay Standard Web Checkout endpoints.
 * Follows strict Controller -> Service -> Gateway/Repository layering.
 */
@RestController
@RequestMapping("/api")
public class RazorpayCheckoutController {

    private final RazorpayCheckoutService checkoutService;

    public RazorpayCheckoutController(RazorpayCheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/create-order")
    public ResponseEntity<?> createOrder(@Valid @RequestBody RazorpayCreateOrderRequest request) {
        try {
            RazorpayCreateOrderResponse response = checkoutService.createOrder(request);
            return ResponseEntity.ok(response);
        } catch (GatewayUnavailableException ex) {
            if (ex.getCause() instanceof HttpClientErrorException.Unauthorized) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.builder()
                        .code("RAZORPAY_AUTH_FAILED")
                        .message("Razorpay authentication failed. Check RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.")
                        .timestamp(Instant.now())
                        .build());
            }
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiError.builder()
                    .code("RAZORPAY_API_ERROR")
                    .message(ex.getMessage())
                    .timestamp(Instant.now())
                    .build());
        }
    }

    @PostMapping("/verify-payment")
    public ResponseEntity<RazorpayVerifyPaymentResponse> verifyPayment(
            @Valid @RequestBody RazorpayVerifyPaymentRequest request
    ) {
        RazorpayVerifyPaymentResponse response = checkoutService.verifyPayment(request);
        if (!response.verified()) {
            return ResponseEntity.badRequest().body(response);
        }
        return ResponseEntity.ok(response);
    }
}
