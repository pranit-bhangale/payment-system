package org.banking.payment.infrastructure.persistence.repository;

import org.banking.payment.infrastructure.persistence.entity.PaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<PaymentEntity, UUID> {
    Optional<PaymentEntity> findByExternalPaymentId(String externalPaymentId);
    Optional<PaymentEntity> findByExternalOrderId(String externalOrderId);
    List<PaymentEntity> findTop20ByOrderByCreatedAtDesc();
}
