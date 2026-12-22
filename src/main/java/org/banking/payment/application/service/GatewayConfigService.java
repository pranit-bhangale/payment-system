package org.banking.payment.application.service;

import org.banking.payment.api.dto.GatewayConfigResponse;
import org.banking.payment.api.dto.UpdateGatewayConfigRequest;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.exception.ResourceNotFoundException;
import org.banking.payment.infrastructure.persistence.entity.GatewayConfigEntity;
import org.banking.payment.infrastructure.persistence.entity.GatewaySupportedCurrencyEntity;
import org.banking.payment.infrastructure.persistence.repository.GatewayConfigRepository;
import org.banking.payment.infrastructure.persistence.repository.GatewaySupportedCurrencyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class GatewayConfigService {

    private final GatewayConfigRepository configRepository;
    private final GatewaySupportedCurrencyRepository currencyRepository;
    private final Clock clock;

    public GatewayConfigService(
            GatewayConfigRepository configRepository,
            GatewaySupportedCurrencyRepository currencyRepository,
            Clock clock
    ) {
        this.configRepository = configRepository;
        this.currencyRepository = currencyRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<GatewayConfigResponse> listGateways() {
        return configRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public GatewayConfigResponse updateGateway(GatewayType type, UpdateGatewayConfigRequest request) {
        GatewayConfigEntity config = configRepository.findByGatewayType(type)
                .orElseThrow(() -> new ResourceNotFoundException("Gateway config not found: " + type));
        Instant now = clock.instant();
        if (request.enabled() != null) {
            config.setEnabled(request.enabled());
        }
        if (request.priority() != null) {
            config.setPriority(request.priority());
        }
        config.setUpdatedAt(now);
        configRepository.save(config);

        if (request.supportedCurrencies() != null) {
            currencyRepository.deleteByGatewayConfigId(config.getId());
            Arrays.stream(request.supportedCurrencies().split(","))
                    .map(String::trim)
                    .filter(c -> !c.isEmpty())
                    .map(c -> c.toUpperCase(Locale.ROOT))
                    .distinct()
                    .map(code -> GatewaySupportedCurrencyEntity.builder()
                            .id(UUID.randomUUID())
                            .gatewayConfig(config)
                            .currencyCode(code)
                            .createdAt(now)
                            .updatedAt(now)
                            .build())
                    .forEach(currencyRepository::save);
        }

        return toResponse(config);
    }

    private GatewayConfigResponse toResponse(GatewayConfigEntity entity) {
        String currencies = currencyRepository.findByGatewayConfigId(entity.getId()).stream()
                .map(GatewaySupportedCurrencyEntity::getCurrencyCode)
                .sorted()
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        return GatewayConfigResponse.builder()
                .id(entity.getId())
                .gatewayType(entity.getGatewayType())
                .enabled(entity.isEnabled())
                .priority(entity.getPriority())
                .supportedCurrencies(currencies)
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
