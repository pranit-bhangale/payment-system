package org.banking.payment.application.service.registry;

import org.banking.payment.application.port.WebhookEventHandler;
import org.banking.payment.domain.enums.WebhookEventType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class WebhookEventHandlerRegistry {

    private final Map<WebhookEventType, WebhookEventHandler> handlers = new EnumMap<>(WebhookEventType.class);

    public WebhookEventHandlerRegistry(List<WebhookEventHandler> handlerBeans) {
        for (WebhookEventHandler handler : handlerBeans) {
            WebhookEventHandler previous = handlers.put(handler.eventType(), handler);
            if (previous != null) {
                throw new IllegalStateException("Duplicate WebhookEventHandler registered for " + handler.eventType());
            }
        }
    }

    public Optional<WebhookEventHandler> find(WebhookEventType type) {
        return Optional.ofNullable(handlers.get(type));
    }
}
