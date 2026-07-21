package com.redbook.common.enums;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderStatusTest {

    @Test
    void shouldHave19States() {
        assertEquals(19, OrderStatus.values().length);
    }

    @Test
    void terminalStatesShouldReturnTrue() {
        assertTrue(OrderStatus.WHITELIST_REJECTED.isTerminal());
        assertTrue(OrderStatus.CREDIT_REJECTED.isTerminal());
        assertTrue(OrderStatus.SIGN_REJECTED.isTerminal());
        assertTrue(OrderStatus.FINAL_REJECTED.isTerminal());
        assertTrue(OrderStatus.TERMINATED.isTerminal());
        assertTrue(OrderStatus.SETTLED.isTerminal());
        assertTrue(OrderStatus.CANCELLED.isTerminal());
    }

    @Test
    void activeStatesShouldReturnFalseForIsTerminal() {
        assertFalse(OrderStatus.NEW.isTerminal());
        assertFalse(OrderStatus.PENDING_INFO.isTerminal());
        assertFalse(OrderStatus.PENDING_WHITELIST.isTerminal());
        assertFalse(OrderStatus.PENDING_CREDIT.isTerminal());
        assertFalse(OrderStatus.PENDING_ACCOUNT.isTerminal());
        assertFalse(OrderStatus.PENDING_SIGN.isTerminal());
        assertFalse(OrderStatus.PENDING_RISK.isTerminal());
        assertFalse(OrderStatus.PENDING_FINAL.isTerminal());
        assertFalse(OrderStatus.PENDING_BANK_SIGN.isTerminal());
        assertFalse(OrderStatus.PENDING_PAYMENT.isTerminal());
        assertFalse(OrderStatus.PENDING_DISBURSE.isTerminal());
    }

    @Test
    void disbursedShouldNotBeTerminal() {
        assertFalse(OrderStatus.DISBURSED.isTerminal());
    }

    @Test
    void preDisbursementStatesShouldBeCancellable() {
        assertTrue(OrderStatus.NEW.isCancellable());
        assertTrue(OrderStatus.PENDING_INFO.isCancellable());
        assertTrue(OrderStatus.PENDING_WHITELIST.isCancellable());
        assertTrue(OrderStatus.PENDING_CREDIT.isCancellable());
        assertTrue(OrderStatus.PENDING_ACCOUNT.isCancellable());
        assertTrue(OrderStatus.PENDING_SIGN.isCancellable());
        assertTrue(OrderStatus.PENDING_RISK.isCancellable());
        assertTrue(OrderStatus.PENDING_FINAL.isCancellable());
        assertTrue(OrderStatus.PENDING_BANK_SIGN.isCancellable());
        assertTrue(OrderStatus.PENDING_PAYMENT.isCancellable());
        assertTrue(OrderStatus.PENDING_DISBURSE.isCancellable());
    }

    @Test
    void disbursedAndTerminalShouldNotBeCancellable() {
        assertFalse(OrderStatus.DISBURSED.isCancellable());
        assertFalse(OrderStatus.SETTLED.isCancellable());
        assertFalse(OrderStatus.CANCELLED.isCancellable());
        assertFalse(OrderStatus.WHITELIST_REJECTED.isCancellable());
        assertFalse(OrderStatus.CREDIT_REJECTED.isCancellable());
        assertFalse(OrderStatus.SIGN_REJECTED.isCancellable());
        assertFalse(OrderStatus.FINAL_REJECTED.isCancellable());
        assertFalse(OrderStatus.TERMINATED.isCancellable());
    }

    @Test
    void everyStatusShouldHaveLabel() {
        for (OrderStatus s : OrderStatus.values()) {
            assertNotNull(s.getLabel(), "Missing label for " + s);
            assertFalse(s.getLabel().isBlank(), "Empty label for " + s);
        }
    }
}
