package org.banking.payment.infrastructure.persistence.repository;

import org.banking.payment.infrastructure.persistence.entity.GatewaySupportedCurrencyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GatewaySupportedCurrencyRepository extends JpaRepository<GatewaySupportedCurrencyEntity, UUID> {
    List<GatewaySupportedCurrencyEntity> findByGatewayConfigId(UUID gatewayConfigId);
    void deleteByGatewayConfigId(UUID gatewayConfigId);
}
