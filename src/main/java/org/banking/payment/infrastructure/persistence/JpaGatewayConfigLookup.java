package org.banking.payment.infrastructure.persistence;

import org.banking.payment.application.port.GatewayConfigLookup;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.infrastructure.persistence.entity.GatewayConfigEntity;
import org.banking.payment.infrastructure.persistence.entity.GatewaySupportedCurrencyEntity;
import org.banking.payment.infrastructure.persistence.repository.GatewayConfigRepository;
import org.banking.payment.infrastructure.persistence.repository.GatewaySupportedCurrencyRepository;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class JpaGatewayConfigLookup implements GatewayConfigLookup {

    private final GatewayConfigRepository configRepository;
    private final GatewaySupportedCurrencyRepository currencyRepository;

    public JpaGatewayConfigLookup(
            GatewayConfigRepository configRepository,
            GatewaySupportedCurrencyRepository currencyRepository
    ) {
        this.configRepository = configRepository;
        this.currencyRepository = currencyRepository;
    }

    @Override
    public boolean isEnabled(GatewayType gatewayType) {
        return configRepository.findByGatewayType(gatewayType)
                .map(GatewayConfigEntity::isEnabled)
                .orElse(false);
    }

    @Override
    public List<GatewayType> findEnabledOrderedByPriority() {
        return configRepository.findByEnabledTrueOrderByPriorityAsc()
                .stream()
                .map(GatewayConfigEntity::getGatewayType)
                .toList();
    }

    @Override
    public Set<String> supportedCurrencies(GatewayType gatewayType) {
        return configRepository.findByGatewayType(gatewayType)
                .map(config -> currencyRepository.findByGatewayConfigId(config.getId()).stream()
                        .map(GatewaySupportedCurrencyEntity::getCurrencyCode)
                        .map(c -> c.trim().toUpperCase(Locale.ROOT))
                        .collect(Collectors.toSet()))
                .orElse(Collections.emptySet());
    }
}
