package org.banking.payment.infrastructure.gateway.stripe;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payment.gateways.stripe")
public record StripeProperties(
        boolean enabled,
        String baseUrl,
        String secretKey,
        String webhookSecret,
        long webhookToleranceSeconds
) {
    public StripeProperties {
        if (webhookToleranceSeconds <= 0) {
            webhookToleranceSeconds = 300;
        }
    }
}
