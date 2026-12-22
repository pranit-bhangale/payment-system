package org.banking.payment.infrastructure.persistence.repository;

import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.infrastructure.persistence.entity.WebhookEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WebhookEventRepository extends JpaRepository<WebhookEventEntity, UUID> {
    Optional<WebhookEventEntity> findByGatewayTypeAndExternalEventId(GatewayType gatewayType, String externalEventId);
}
