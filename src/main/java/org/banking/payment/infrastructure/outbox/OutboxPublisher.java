package org.banking.payment.infrastructure.outbox;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.banking.payment.domain.enums.OutboxStatus;
import org.banking.payment.infrastructure.persistence.entity.OutboxEventEntity;
import org.banking.payment.infrastructure.persistence.repository.OutboxEventRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Polls pending outbox events and publishes them reliably after commit.
 * Swap the log call for Kafka/RabbitMQ/SQS producer without touching core services.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${payment.outbox.poll-interval-ms:5000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEventEntity> pending = repository.findTop100ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        for (OutboxEventEntity event : pending) {
            try {
                log.info("Publishing outbox event: type={}, aggregateId={}", event.getEventType(), event.getAggregateId());
                var now = clock.instant();
                event.setStatus(OutboxStatus.PUBLISHED);
                event.setPublishedAt(now);
                event.setUpdatedAt(now);
                repository.save(event);
            } catch (Exception e) {
                log.error("Failed to publish outbox event {}: {}", event.getId(), e.getMessage());
                event.setStatus(OutboxStatus.FAILED);
                event.setUpdatedAt(clock.instant());
                repository.save(event);
            }
        }
    }
}
