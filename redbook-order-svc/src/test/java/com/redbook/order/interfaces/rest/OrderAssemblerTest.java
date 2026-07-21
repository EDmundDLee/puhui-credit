package com.redbook.order.interfaces.rest;

import com.redbook.common.dto.OrderDetailDTO;
import com.redbook.common.enums.OrderStatus;
import com.redbook.order.domain.Order;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class OrderAssemblerTest {

    private final OrderAssembler assembler = new OrderAssembler();

    @Test
    void pendingCreditShouldHaveH5RedirectAction() {
        Order order = orderWithStatus(OrderStatus.PENDING_CREDIT);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertNotNull(dto.getAvailableActions());
        assertEquals(2, dto.getAvailableActions().size()); // GO_CREDIT + CANCEL
        assertEquals("GO_CREDIT", dto.getAvailableActions().get(0).getAction());
        assertEquals("H5_REDIRECT", dto.getAvailableActions().get(0).getType());
    }

    @Test
    void pendingAccountShouldHaveAccountAction() {
        Order order = orderWithStatus(OrderStatus.PENDING_ACCOUNT);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertEquals(2, dto.getAvailableActions().size()); // GO_ACCOUNT + CANCEL
        assertEquals("GO_ACCOUNT", dto.getAvailableActions().get(0).getAction());
    }

    @Test
    void pendingBankSignShouldHaveSignAction() {
        Order order = orderWithStatus(OrderStatus.PENDING_BANK_SIGN);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        boolean hasGoBankSign = dto.getAvailableActions().stream()
                .anyMatch(a -> "GO_BANK_SIGN".equals(a.getAction()));
        assertTrue(hasGoBankSign);
    }

    @Test
    void disbursedShouldHaveDrawAndRepay() {
        Order order = orderWithStatus(OrderStatus.DISBURSED);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertEquals(2, dto.getAvailableActions().size()); // GO_DRAW + GO_REPAY (no CANCEL)
        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "GO_DRAW".equals(a.getAction())));
        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "GO_REPAY".equals(a.getAction())));
    }

    @Test
    void whitelistRejectedShouldHaveResubmit() {
        Order order = orderWithStatus(OrderStatus.WHITELIST_REJECTED);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "RESUBMIT".equals(a.getAction())));
    }

    @Test
    void creditRejectedShouldHaveResubmit() {
        Order order = orderWithStatus(OrderStatus.CREDIT_REJECTED);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "RESUBMIT".equals(a.getAction())));
    }

    @Test
    void signRejectedShouldHaveResubmit() {
        Order order = orderWithStatus(OrderStatus.SIGN_REJECTED);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "RESUBMIT".equals(a.getAction())));
    }

    @Test
    void finalRejectedShouldHaveResubmit() {
        Order order = orderWithStatus(OrderStatus.FINAL_REJECTED);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "RESUBMIT".equals(a.getAction())));
    }

    @Test
    void settledShouldHaveViewDetailOnly() {
        Order order = orderWithStatus(OrderStatus.SETTLED);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertEquals(1, dto.getAvailableActions().size());
        assertEquals("VIEW_DETAIL", dto.getAvailableActions().get(0).getAction());
    }

    @Test
    void newStatusShouldHaveCancelAction() {
        Order order = orderWithStatus(OrderStatus.NEW);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "CANCEL".equals(a.getAction())));
    }

    @Test
    void pendingWhitelistShouldHaveReturnAndCancel() {
        Order order = orderWithStatus(OrderStatus.PENDING_WHITELIST);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "RETURN".equals(a.getAction())));
        assertTrue(dto.getAvailableActions().stream().anyMatch(a -> "CANCEL".equals(a.getAction())));
    }

    @Test
    void shouldSetStatusLabel() {
        Order order = orderWithStatus(OrderStatus.PENDING_CREDIT);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertEquals("待银行授信", dto.getStatusLabel());
    }

    @Test
    void shouldMapOrderFields() {
        Order order = orderWithStatus(OrderStatus.NEW);
        OrderDetailDTO dto = assembler.toDetailDTO(order);

        assertEquals(1L, dto.getOrderId());
        assertEquals("RB-TEST-001", dto.getOrderNo());
        assertEquals(OrderStatus.NEW.getCode(), dto.getStatus());
        assertEquals(new BigDecimal("50000"), dto.getApplyAmount());
    }

    private Order orderWithStatus(OrderStatus status) {
        Order order = new Order();
        order.setId(1L);
        order.setOrderNo("RB-TEST-001");
        order.setStatus(status.getCode());
        order.setApplyAmount(new BigDecimal("50000"));
        return order;
    }
}
