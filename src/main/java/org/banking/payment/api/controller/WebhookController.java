package org.banking.payment.api.controller;

import org.banking.payment.application.service.WebhookService;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.WebhookEventStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.Map;

/**
 * Single webhook entry point for all gateways.
 * Reads the exact raw body bytes so HMAC signatures verify cleanly before JSON parsing.
 */
@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

    private final WebhookService webhookService;

    public WebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping("/{gateway}")
    public ResponseEntity<Map<String, String>> receiveWebhook(
            @PathVariable String gateway,
            @RequestBody byte[] rawBody,
            @RequestHeader Map<String, String> headers
    ) {
        GatewayType gatewayType = GatewayType.valueOf(gateway.trim().toUpperCase(Locale.ROOT));
        WebhookEventStatus status = webhookService.processWebhook(gatewayType, rawBody, headers);
        return ResponseEntity.ok(Map.of("status", status.name()));
    }
}
