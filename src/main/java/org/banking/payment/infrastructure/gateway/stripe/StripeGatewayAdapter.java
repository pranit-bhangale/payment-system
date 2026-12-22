package org.banking.payment.infrastructure.gateway.stripe;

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
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Locale;
import java.util.Map;

@Component
public class StripeGatewayAdapter implements PaymentGateway {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;

    public StripeGatewayAdapter(StripeProperties properties, RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder
                .baseUrl(properties.baseUrl())
                .defaultHeader("Authorization", "Bearer " + properties.secretKey())
                .build();
    }

    @Override
    public GatewayType gatewayType() {
        return GatewayType.STRIPE;
    }

    @Override
    public GatewayPaymentResponse createPayment(GatewayPaymentRequest request) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("amount", String.valueOf(request.amountMinor()));
        form.add("currency", request.currency().toLowerCase(Locale.ROOT));
        form.add("metadata[payment_id]", request.paymentId().toString());
        form.add("metadata[merchant_order_id]", request.merchantOrderId());
        if (request.description() != null && !request.description().isBlank()) {
            form.add("description", request.description());
        }
        try {
            Map<String, Object> response = restClient.post()
                    .uri("/payment_intents")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(MAP_TYPE);

            if (response == null || !response.containsKey("id")) {
                throw new GatewayUnavailableException("Stripe returned an empty PaymentIntent response");
            }
            String intentId = String.valueOf(response.get("id"));
            String clientSecret = response.get("client_secret") != null
                    ? String.valueOf(response.get("client_secret")) : null;
            return GatewayPaymentResponse.builder()
                    .gatewayType(GatewayType.STRIPE)
                    .externalOrderId(intentId)
                    .externalPaymentId(intentId)
                    .clientSecret(clientSecret)
                    .status(PaymentStatus.PENDING)
                    .rawResponse(response)
                    .build();
        } catch (RestClientException e) {
            throw new GatewayUnavailableException("Failed to create Stripe PaymentIntent", e);
        }
    }

    @Override
    public GatewayRefundResponse refund(GatewayRefundRequest request) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("payment_intent", request.externalPaymentId());
        form.add("amount", String.valueOf(request.amountMinor()));
        if (request.reason() != null && !request.reason().isBlank()) {
            form.add("metadata[reason]", request.reason());
        }
        try {
            Map<String, Object> response = restClient.post()
                    .uri("/refunds")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(MAP_TYPE);

            if (response == null || !response.containsKey("id")) {
                throw new GatewayUnavailableException("Stripe returned an empty refund response");
            }
            String statusRaw = String.valueOf(response.getOrDefault("status", "pending"));
            RefundStatus status = switch (statusRaw.toLowerCase(Locale.ROOT)) {
                case "succeeded" -> RefundStatus.SUCCEEDED;
                case "failed", "canceled" -> RefundStatus.FAILED;
                default -> RefundStatus.PENDING;
            };
            return GatewayRefundResponse.builder()
                    .gatewayType(GatewayType.STRIPE)
                    .externalRefundId(String.valueOf(response.get("id")))
                    .status(status)
                    .build();
        } catch (RestClientException e) {
            throw new GatewayUnavailableException("Failed to initiate Stripe refund", e);
        }
    }
}
