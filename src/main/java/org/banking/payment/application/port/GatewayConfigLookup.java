package org.banking.payment.application.port;

import org.banking.payment.domain.enums.GatewayType;

import java.util.List;
import java.util.Set;

/**
 * Read port for runtime gateway configuration (decouples routers from JPA).
 */
public interface GatewayConfigLookup {

    boolean isEnabled(GatewayType gatewayType);

    List<GatewayType> findEnabledOrderedByPriority();

    Set<String> supportedCurrencies(GatewayType gatewayType);
}
