package org.banking.payment.application.port;

import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.model.GatewayPaymentRequest;
import org.banking.payment.domain.model.GatewayPaymentResponse;
import org.banking.payment.domain.model.GatewayRefundRequest;
import org.banking.payment.domain.model.GatewayRefundResponse;

/**
 * Strategy contract implemented by every payment gateway adapter.
 * Adding a new gateway requires zero changes to core orchestration.
 */
public interface PaymentGateway {

    GatewayType gatewayType();

    GatewayPaymentResponse createPayment(GatewayPaymentRequest request);

    GatewayRefundResponse refund(GatewayRefundRequest request);
}
