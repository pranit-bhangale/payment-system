package org.banking.payment.infrastructure.persistence.repository;

import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.infrastructure.persistence.entity.GatewayConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GatewayConfigRepository extends JpaRepository<GatewayConfigEntity, UUID> {
    Optional<GatewayConfigEntity> findByGatewayType(GatewayType gatewayType);
    List<GatewayConfigEntity> findByEnabledTrueOrderByPriorityAsc();
}
