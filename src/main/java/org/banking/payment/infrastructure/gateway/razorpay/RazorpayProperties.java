package org.banking.payment.infrastructure.gateway.razorpay;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payment.gateways.razorpay")
public record RazorpayProperties(
        boolean enabled,
        String baseUrl,
        String keyId,
        String keySecret,
        String webhookSecret
) {
}
