package org.banking.payment.application.service.registry;

import org.banking.payment.application.port.WebhookProcessor;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class WebhookProcessorRegistry {

    private final Map<GatewayType, WebhookProcessor> processors = new EnumMap<>(GatewayType.class);

    public WebhookProcessorRegistry(List<WebhookProcessor> processorBeans) {
        for (WebhookProcessor processor : processorBeans) {
            WebhookProcessor previous = processors.put(processor.gatewayType(), processor);
            if (previous != null) {
                throw new IllegalStateException("Duplicate WebhookProcessor registered for " + processor.gatewayType());
            }
        }
    }

    public WebhookProcessor get(GatewayType type) {
        WebhookProcessor processor = processors.get(type);
        if (processor == null) {
            throw new GatewayUnavailableException("No webhook processor registered for: " + type);
        }
        return processor;
    }
}
