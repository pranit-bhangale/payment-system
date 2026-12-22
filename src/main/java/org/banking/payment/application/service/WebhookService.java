package org.banking.payment.application.service;

import org.banking.payment.application.port.WebhookEventHandler;
import org.banking.payment.application.port.WebhookProcessor;
import org.banking.payment.application.service.registry.WebhookEventHandlerRegistry;
import org.banking.payment.application.service.registry.WebhookProcessorRegistry;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.enums.WebhookEventStatus;
import org.banking.payment.domain.model.NormalizedWebhookEvent;
import org.banking.payment.infrastructure.persistence.entity.WebhookEventEntity;
import org.banking.payment.infrastructure.persistence.repository.WebhookEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    private final WebhookProcessorRegistry processorRegistry;
    private final WebhookEventHandlerRegistry handlerRegistry;
    private final WebhookEventRepository webhookEventRepository;
    private final Clock clock;

    public WebhookService(
            WebhookProcessorRegistry processorRegistry,
            WebhookEventHandlerRegistry handlerRegistry,
            WebhookEventRepository webhookEventRepository,
            Clock clock
    ) {
        this.processorRegistry = processorRegistry;
        this.handlerRegistry = handlerRegistry;
        this.webhookEventRepository = webhookEventRepository;
        this.clock = clock;
    }

    @Transactional
    public WebhookEventStatus processWebhook(GatewayType gatewayType, byte[] rawBody, Map<String, String> headers) {
        WebhookProcessor processor = processorRegistry.get(gatewayType);
        NormalizedWebhookEvent event = processor.verifyAndParse(rawBody, headers);

        Optional<WebhookEventEntity> existing =
                webhookEventRepository.findByGatewayTypeAndExternalEventId(gatewayType, event.externalEventId());
        if (existing.isPresent()) {
            log.info("Duplicate webhook ignored: gateway={}, eventId={}", gatewayType, event.externalEventId());
            return WebhookEventStatus.IGNORED;
        }

        Instant now = clock.instant();
        WebhookEventEntity record = WebhookEventEntity.builder()
                .id(UUID.randomUUID())
                .gatewayType(gatewayType)
                .externalEventId(event.externalEventId())
                .eventType(event.eventType().name())
                .externalOrderId(event.externalOrderId())
                .externalPaymentId(event.externalPaymentId())
                .externalRefundId(event.externalRefundId())
                .status(WebhookEventStatus.RECEIVED)
                .receivedAt(now)
                .createdAt(now)
                .updatedAt(now)
                .build();
        webhookEventRepository.save(record);

        try {
            Optional<WebhookEventHandler> handler = handlerRegistry.find(event.eventType());
            WebhookEventStatus outcome = handler
                    .map(h -> h.handle(event))
                    .orElse(WebhookEventStatus.IGNORED);

            Instant processedAt = clock.instant();
            record.setStatus(outcome);
            record.setProcessedAt(processedAt);
            record.setUpdatedAt(processedAt);
            webhookEventRepository.save(record);
            return outcome;
        } catch (RuntimeException e) {
            Instant failedAt = clock.instant();
            record.setStatus(WebhookEventStatus.FAILED);
            record.setProcessedAt(failedAt);
            record.setUpdatedAt(failedAt);
            webhookEventRepository.save(record);
            throw e;
        }
    }
}
