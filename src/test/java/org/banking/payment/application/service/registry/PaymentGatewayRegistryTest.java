package org.banking.payment.application.service.registry;

import org.banking.payment.application.port.PaymentGateway;
import org.banking.payment.domain.enums.GatewayType;
import org.banking.payment.domain.exception.GatewayUnavailableException;
import org.banking.payment.domain.model.GatewayPaymentRequest;
import org.banking.payment.domain.model.GatewayPaymentResponse;
import org.banking.payment.domain.model.GatewayRefundRequest;
import org.banking.payment.domain.model.GatewayRefundResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentGatewayRegistryTest {

    @Test
    void resolvesRegisteredGatewayAtRuntime() {
        PaymentGateway razorpay = stubGateway(GatewayType.RAZORPAY);
        PaymentGateway stripe = stubGateway(GatewayType.STRIPE);

        PaymentGatewayRegistry registry = new PaymentGatewayRegistry(List.of(razorpay, stripe));

        assertSame(razorpay, registry.get(GatewayType.RAZORPAY));
        assertSame(stripe, registry.get(GatewayType.STRIPE));
        assertTrue(registry.supports(GatewayType.RAZORPAY));
    }

    @Test
    void throwsWhenGatewayIsMissing() {
        PaymentGatewayRegistry registry = new PaymentGatewayRegistry(List.of(stubGateway(GatewayType.STRIPE)));
        assertThrows(GatewayUnavailableException.class, () -> registry.get(GatewayType.RAZORPAY));
    }

    @Test
    void rejectsDuplicateGatewayRegistration() {
        assertThrows(IllegalStateException.class,
                () -> new PaymentGatewayRegistry(List.of(
                        stubGateway(GatewayType.STRIPE),
                        stubGateway(GatewayType.STRIPE)
                )));
    }

    private PaymentGateway stubGateway(GatewayType type) {
        return new PaymentGateway() {
            @Override
            public GatewayType gatewayType() {
                return type;
            }

            @Override
            public GatewayPaymentResponse createPayment(GatewayPaymentRequest request) {
                throw new UnsupportedOperationException();
            }

            @Override
            public GatewayRefundResponse refund(GatewayRefundRequest request) {
                throw new UnsupportedOperationException();
            }
        };
    }
}
