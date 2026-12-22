package org.banking.payment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * 1NF normalized child table storing one currency code per row for each gateway.
 */
@Entity
@Table(
        name = "gateway_supported_currencies",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_gateway_currency",
                columnNames = {"gateway_config_id", "currency_code"}
        )
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class GatewaySupportedCurrencyEntity extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gateway_config_id", nullable = false)
    private GatewayConfigEntity gatewayConfig;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;
}
