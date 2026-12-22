package org.banking.payment.infrastructure.persistence.repository;

import org.banking.payment.infrastructure.persistence.entity.PaymentAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttemptEntity, UUID> {
    List<PaymentAttemptEntity> findByPaymentIdOrderByCreatedAtAsc(UUID paymentId);
}
