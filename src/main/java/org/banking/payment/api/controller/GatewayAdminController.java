package org.banking.payment.api.controller;

import jakarta.validation.Valid;
import org.banking.payment.api.dto.GatewayConfigResponse;
import org.banking.payment.api.dto.UpdateGatewayConfigRequest;
import org.banking.payment.application.service.GatewayConfigService;
import org.banking.payment.domain.enums.GatewayType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

/**
 * Enables runtime gateway toggling and priority changes without redeploying.
 * Strictly follows Controller -> Service -> Repository layering.
 */
@RestController
@RequestMapping("/api/v1/admin/gateways")
public class GatewayAdminController {

    private final GatewayConfigService gatewayConfigService;

    public GatewayAdminController(GatewayConfigService gatewayConfigService) {
        this.gatewayConfigService = gatewayConfigService;
    }

    @GetMapping
    public List<GatewayConfigResponse> listGateways() {
        return gatewayConfigService.listGateways();
    }

    @PatchMapping("/{gateway}")
    public GatewayConfigResponse updateGateway(
            @PathVariable String gateway,
            @Valid @RequestBody UpdateGatewayConfigRequest request
    ) {
        GatewayType type = GatewayType.valueOf(gateway.trim().toUpperCase(Locale.ROOT));
        return gatewayConfigService.updateGateway(type, request);
    }
}
