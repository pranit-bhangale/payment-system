package org.banking.payment.infrastructure.outbox;

import lombok.RequiredArgsConstructor;
import org.banking.payment.domain.enums.OutboxStatus;
import org.banking.payment.infrastructure.persistence.entity.OutboxEventEntity;
import org.banking.payment.infrastructure.persistence.repository.OutboxEventRepository;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OutboxEventWriter {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    
    public void enqueue(String aggregateType, UUID aggregateId, String eventType, Map<String, Object> payload) {
        var now = clock.instant();
        OutboxEventEntity entity = OutboxEventEntity.builder()
                .id(UUID.randomUUID())
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(objectMapper.writeValueAsString(payload))
                .status(OutboxStatus.PENDING)
                .createdAt(now)
                .updatedAt(now)
                .build();
        repository.save(entity);
    }
}
