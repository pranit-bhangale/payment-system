package org.banking.payment.application.port;

import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.model.NormalizedWebhookEvent;

import java.util.Map;

/**
 * Verifies the cryptographic signature on the raw webhook body and adapts
 * the vendor-specific JSON payload into a canonical NormalizedWebhookEvent.
 */
public interface WebhookProcessor {

    GatewayType gatewayType();

    NormalizedWebhookEvent verifyAndParse(byte[] rawBody, Map<String, String> headers);
}
