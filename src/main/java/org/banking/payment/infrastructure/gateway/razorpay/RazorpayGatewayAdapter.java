package org.banking.payment.infrastructure.gateway.razorpay;

import org.banking.payment.application.port.PaymentGateway;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.enums.RefundStatus;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.banking.payment.domain.model.GatewayPaymentRequest;
import org.banking.payment.domain.model.GatewayPaymentResponse;
import org.banking.payment.domain.model.GatewayRefundRequest;
import org.banking.payment.domain.model.GatewayRefundResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Component
public class RazorpayGatewayAdapter implements PaymentGateway {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public RazorpayGatewayAdapter(RazorpayProperties properties, RestClient.Builder restClientBuilder) {
        String basicAuth = Base64.getEncoder().encodeToString(
                (properties.keyId() + ":" + properties.keySecret()).getBytes(StandardCharsets.UTF_8)
        );
        this.restClient = restClientBuilder
                .baseUrl(properties.baseUrl())
                .defaultHeader("Authorization", "Basic " + basicAuth)
                .build();
    }

    @Override
    public GatewayType gatewayType() {
        return GatewayType.RAZORPAY;
    }

    @Override
    public GatewayPaymentResponse createPayment(GatewayPaymentRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("amount", request.amountMinor());
        body.put("currency", request.currency());
        body.put("receipt", request.merchantOrderId());
        if (request.metadata() != null && !request.metadata().isEmpty()) {
            body.put("notes", request.metadata());
        }
        try {
            Map<String, Object> response = restClient.post()
                    .uri("/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(MAP_TYPE);
            if (response == null || !response.containsKey("id")) {
                throw new GatewayUnavailableException("Razorpay returned an empty order response");
            }
            return GatewayPaymentResponse.builder()
                    .gatewayType(GatewayType.RAZORPAY)
                    .externalOrderId(String.valueOf(response.get("id")))
                    .status(PaymentStatus.PENDING)
                    .rawResponse(response)
                    .build();
        } catch (RestClientException e) {
            throw new GatewayUnavailableException("Failed to create Razorpay order", e);
        }
    }

    @Override
    public GatewayRefundResponse refund(GatewayRefundRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("amount", request.amountMinor());
        if (request.reason() != null && !request.reason().isBlank()) {
            body.put("notes", Map.of("reason", request.reason()));
        }
        try {
            Map<String, Object> response = restClient.post()
                    .uri("/payments/{paymentId}/refund", request.externalPaymentId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(MAP_TYPE);
            if (response == null || !response.containsKey("id")) {
                throw new GatewayUnavailableException("Razorpay returned an empty refund response");
            }
            String statusRaw = String.valueOf(response.getOrDefault("status", "pending"));
            RefundStatus status = "processed".equalsIgnoreCase(statusRaw)
                    ? RefundStatus.SUCCEEDED : RefundStatus.PENDING;
            return GatewayRefundResponse.builder()
                    .gatewayType(GatewayType.RAZORPAY)
                    .externalRefundId(String.valueOf(response.get("id")))
                    .status(status)
                    .build();
        } catch (RestClientException e) {
            throw new GatewayUnavailableException("Failed to initiate Razorpay refund", e);
        }
    }
}
