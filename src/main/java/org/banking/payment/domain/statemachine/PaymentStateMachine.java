package org.banking.payment.domain.statemachine;

import org.banking.payment.domain.enums.PaymentStatus;
import org.banking.payment.domain.exception.InvalidStateTransitionException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Enforces legal payment lifecycle transitions so out-of-order webhooks
 * or duplicate calls never corrupt payment state.
 */
@Component
public class PaymentStateMachine {

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED_TRANSITIONS =
            new EnumMap<>(PaymentStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(PaymentStatus.CREATED, EnumSet.of(
                PaymentStatus.PENDING,
                PaymentStatus.FAILED
        ));
        ALLOWED_TRANSITIONS.put(PaymentStatus.PENDING, EnumSet.of(
                PaymentStatus.AUTHORIZED,
                PaymentStatus.CAPTURED,
                PaymentStatus.FAILED
        ));
        ALLOWED_TRANSITIONS.put(PaymentStatus.AUTHORIZED, EnumSet.of(
                PaymentStatus.CAPTURED,
                PaymentStatus.FAILED
        ));
        ALLOWED_TRANSITIONS.put(PaymentStatus.CAPTURED, EnumSet.of(
                PaymentStatus.REFUND_PENDING
        ));
        ALLOWED_TRANSITIONS.put(PaymentStatus.REFUND_PENDING, EnumSet.of(
                PaymentStatus.REFUNDED,
                PaymentStatus.CAPTURED
        ));
        ALLOWED_TRANSITIONS.put(PaymentStatus.FAILED, EnumSet.noneOf(PaymentStatus.class));
        ALLOWED_TRANSITIONS.put(PaymentStatus.REFUNDED, EnumSet.noneOf(PaymentStatus.class));
    }

    public PaymentStatus transition(PaymentStatus from, PaymentStatus to) {
        if (!canTransition(from, to)) throw new InvalidStateTransitionException(from, to);
        return to;
    }

    public boolean canTransition(PaymentStatus from, PaymentStatus to) {
        if (from == null || to == null) return false;
        return ALLOWED_TRANSITIONS.getOrDefault(from, EnumSet.noneOf(PaymentStatus.class)).contains(to);
    }

    /**
     * Returns true when an incoming webhook reflects an earlier/already-satisfied
     * status (e.g., AUTHORIZED arriving after CAPTURED), which should be ignored safely.
     */
    public boolean isStaleOrDuplicate(PaymentStatus current, PaymentStatus incoming) {
        if (current == incoming) return true;
        return (current == PaymentStatus.CAPTURED && incoming == PaymentStatus.AUTHORIZED)
                || (current == PaymentStatus.REFUNDED && (incoming == PaymentStatus.CAPTURED || incoming == PaymentStatus.AUTHORIZED));
    }
}
