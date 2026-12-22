package org.banking.payment.domain.statemachine;

import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentStateMachineTest {

    private final PaymentStateMachine stateMachine = new PaymentStateMachine();

    @Test
    void allowsHappyPathLifecycle() {
        assertEquals(PaymentStatus.PENDING, stateMachine.transition(PaymentStatus.CREATED, PaymentStatus.PENDING));
        assertEquals(PaymentStatus.AUTHORIZED, stateMachine.transition(PaymentStatus.PENDING, PaymentStatus.AUTHORIZED));
        assertEquals(PaymentStatus.CAPTURED, stateMachine.transition(PaymentStatus.AUTHORIZED, PaymentStatus.CAPTURED));
        assertEquals(PaymentStatus.REFUND_PENDING, stateMachine.transition(PaymentStatus.CAPTURED, PaymentStatus.REFUND_PENDING));
        assertEquals(PaymentStatus.REFUNDED, stateMachine.transition(PaymentStatus.REFUND_PENDING, PaymentStatus.REFUNDED));
    }

    @Test
    void allowsDirectPendingToCapturedForOutOfOrderWebhooks() {
        assertEquals(PaymentStatus.CAPTURED, stateMachine.transition(PaymentStatus.PENDING, PaymentStatus.CAPTURED));
    }

    @Test
    void rejectsIllegalTransitionFromTerminalStates() {
        assertThrows(InvalidStateTransitionException.class,
                () -> stateMachine.transition(PaymentStatus.FAILED, PaymentStatus.CAPTURED));
        assertThrows(InvalidStateTransitionException.class,
                () -> stateMachine.transition(PaymentStatus.REFUNDED, PaymentStatus.CAPTURED));
    }

    @Test
    void detectsStaleOrDuplicateEvents() {
        assertTrue(stateMachine.isStaleOrDuplicate(PaymentStatus.CAPTURED, PaymentStatus.AUTHORIZED));
        assertTrue(stateMachine.isStaleOrDuplicate(PaymentStatus.CAPTURED, PaymentStatus.CAPTURED));
        assertTrue(stateMachine.isStaleOrDuplicate(PaymentStatus.REFUNDED, PaymentStatus.CAPTURED));
        assertFalse(stateMachine.isStaleOrDuplicate(PaymentStatus.PENDING, PaymentStatus.CAPTURED));
    }
}
