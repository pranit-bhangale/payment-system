package org.banking.payment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.banking.payment.domain.enums.GatewayType;

@Entity
@Table(name = "gateway_configs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayConfigEntity extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "gateway_type", nullable = false, unique = true, length = 32)
    private GatewayType gatewayType;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "priority", nullable = false)
    private int priority;
}
