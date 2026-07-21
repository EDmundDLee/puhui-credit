package com.redbook.order.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderStateMachineEventTest {

    @Test
    void shouldHave29Events() {
        assertEquals(29, OrderStateMachineEvent.values().length);
    }

    @Test
    void forwardEventsShouldExist() {
        assertNotNull(OrderStateMachineEvent.valueOf("SUBMIT_INFO"));
        assertNotNull(OrderStateMachineEvent.valueOf("INFO_COMPLETED"));
        assertNotNull(OrderStateMachineEvent.valueOf("CREDIT_APPROVED"));
        assertNotNull(OrderStateMachineEvent.valueOf("ACCOUNT_OPENED"));
        assertNotNull(OrderStateMachineEvent.valueOf("BANK_SIGN_COMPLETED"));
        assertNotNull(OrderStateMachineEvent.valueOf("DISBURSE_COMPLETED"));
        assertNotNull(OrderStateMachineEvent.valueOf("SETTLE"));
    }

    @Test
    void rollbackEventsShouldExist() {
        assertNotNull(OrderStateMachineEvent.valueOf("INFO_REJECTED"));
        assertNotNull(OrderStateMachineEvent.valueOf("WHITELIST_RETURN"));
        assertNotNull(OrderStateMachineEvent.valueOf("SIGN_RETURN"));
        assertNotNull(OrderStateMachineEvent.valueOf("RISK_RETURN"));
        assertNotNull(OrderStateMachineEvent.valueOf("FINAL_RETURN"));
        assertNotNull(OrderStateMachineEvent.valueOf("BANK_SIGN_RETURN"));
    }

    @Test
    void resubmitEventsShouldExist() {
        assertNotNull(OrderStateMachineEvent.valueOf("WHITELIST_RESUBMIT"));
        assertNotNull(OrderStateMachineEvent.valueOf("CREDIT_RESUBMIT"));
        assertNotNull(OrderStateMachineEvent.valueOf("SIGN_RESUBMIT"));
        assertNotNull(OrderStateMachineEvent.valueOf("FINAL_RESUBMIT"));
    }

    @Test
    void cancelEventShouldExist() {
        assertNotNull(OrderStateMachineEvent.valueOf("USER_CANCEL"));
    }

    @Test
    void allEventsShouldBeDistinct() {
        assertEquals(29, java.util.Set.of(OrderStateMachineEvent.values()).size());
    }
}
