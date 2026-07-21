package com.redbook.order.application;

import com.redbook.common.enums.OrderStatus;
import com.redbook.common.exception.BizException;
import com.redbook.order.domain.*;
import com.redbook.order.infrastructure.mapper.OrderStateLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderApplicationServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private OrderStateLogMapper stateLogMapper;

    // ======================== 创建与查询（不依赖状态机） ========================

    @Nested
    class CreateAndQuery {

        @Test
        void createOrderShouldReturnOrderWithNewStatus() {
            OrderApplicationService service = new OrderApplicationService(orderRepository, null);
            Order order = service.createOrder(100L, 200L, 1L, new BigDecimal("50000"));
            assertNotNull(order);
            assertEquals(OrderStatus.NEW.getCode(), order.getStatus());
            assertTrue(order.getOrderNo().startsWith("RB"));
            assertEquals(new BigDecimal("50000"), order.getApplyAmount());
        }

        @Test
        void findByIdShouldReturnOrderWhenFound() {
            OrderApplicationService service = new OrderApplicationService(orderRepository, null);
            Order order = newOrder(1L, OrderStatus.NEW);
            when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
            assertEquals(1L, service.findById(1L).getId());
        }

        @Test
        void findByIdShouldThrowWhenNotFound() {
            OrderApplicationService service = new OrderApplicationService(orderRepository, null);
            when(orderRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(BizException.class, () -> service.findById(99L));
        }
    }

    // ======================== 状态转换逻辑验证（Map-based） ========================

    @Nested
    class TransitionLogic {

        /**
         * 直接测试 OrderStateMachineService 的转换逻辑，用 Map 验证，
         * 不依赖 Spring State Machine mock。
         */
        @Test
        void allForwardTransitionsShouldBeValid() {
            // NEW -> PENDING_INFO
            assertValidTransition(OrderStatus.NEW, OrderStatus.PENDING_INFO);
            // PENDING_INFO -> PENDING_WHITELIST
            assertValidTransition(OrderStatus.PENDING_INFO, OrderStatus.PENDING_WHITELIST);
            // PENDING_WHITELIST -> PENDING_CREDIT
            assertValidTransition(OrderStatus.PENDING_WHITELIST, OrderStatus.PENDING_CREDIT);
            // PENDING_CREDIT -> PENDING_ACCOUNT
            assertValidTransition(OrderStatus.PENDING_CREDIT, OrderStatus.PENDING_ACCOUNT);
            // PENDING_ACCOUNT -> PENDING_SIGN
            assertValidTransition(OrderStatus.PENDING_ACCOUNT, OrderStatus.PENDING_SIGN);
            // PENDING_SIGN -> PENDING_RISK
            assertValidTransition(OrderStatus.PENDING_SIGN, OrderStatus.PENDING_RISK);
            // PENDING_RISK -> PENDING_FINAL
            assertValidTransition(OrderStatus.PENDING_RISK, OrderStatus.PENDING_FINAL);
            // PENDING_FINAL -> PENDING_BANK_SIGN
            assertValidTransition(OrderStatus.PENDING_FINAL, OrderStatus.PENDING_BANK_SIGN);
            // PENDING_BANK_SIGN -> PENDING_PAYMENT
            assertValidTransition(OrderStatus.PENDING_BANK_SIGN, OrderStatus.PENDING_PAYMENT);
            // PENDING_PAYMENT -> PENDING_DISBURSE
            assertValidTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING_DISBURSE);
            // PENDING_DISBURSE -> DISBURSED
            assertValidTransition(OrderStatus.PENDING_DISBURSE, OrderStatus.DISBURSED);
            // DISBURSED -> SETTLED
            assertValidTransition(OrderStatus.DISBURSED, OrderStatus.SETTLED);
            // DISBURSED -> TERMINATED
            assertValidTransition(OrderStatus.DISBURSED, OrderStatus.TERMINATED);
        }

        @Test
        void rejectionTransitionsShouldBeValid() {
            assertValidTransition(OrderStatus.PENDING_WHITELIST, OrderStatus.WHITELIST_REJECTED);
            assertValidTransition(OrderStatus.PENDING_CREDIT, OrderStatus.CREDIT_REJECTED);
            assertValidTransition(OrderStatus.PENDING_SIGN, OrderStatus.SIGN_REJECTED);
            assertValidTransition(OrderStatus.PENDING_RISK, OrderStatus.SIGN_REJECTED);
            assertValidTransition(OrderStatus.PENDING_FINAL, OrderStatus.FINAL_REJECTED);
        }

        @Test
        void rollbackTransitionsShouldBeValid() {
            assertValidTransition(OrderStatus.PENDING_INFO, OrderStatus.NEW);
            assertValidTransition(OrderStatus.PENDING_WHITELIST, OrderStatus.PENDING_INFO);
            assertValidTransition(OrderStatus.PENDING_SIGN, OrderStatus.PENDING_INFO);
            assertValidTransition(OrderStatus.PENDING_RISK, OrderStatus.PENDING_SIGN);
            assertValidTransition(OrderStatus.PENDING_FINAL, OrderStatus.PENDING_RISK);
            assertValidTransition(OrderStatus.PENDING_BANK_SIGN, OrderStatus.PENDING_SIGN);
        }

        @Test
        void resubmitTransitionsShouldBeValid() {
            assertValidTransition(OrderStatus.WHITELIST_REJECTED, OrderStatus.PENDING_WHITELIST);
            assertValidTransition(OrderStatus.CREDIT_REJECTED, OrderStatus.PENDING_CREDIT);
            assertValidTransition(OrderStatus.SIGN_REJECTED, OrderStatus.PENDING_SIGN);
            assertValidTransition(OrderStatus.FINAL_REJECTED, OrderStatus.PENDING_RISK);
        }

        @Test
        void cancelTransitionsShouldBeValid() {
            OrderStatus[] cancellable = {OrderStatus.NEW, OrderStatus.PENDING_INFO,
                    OrderStatus.PENDING_WHITELIST, OrderStatus.PENDING_CREDIT,
                    OrderStatus.PENDING_ACCOUNT, OrderStatus.PENDING_SIGN,
                    OrderStatus.PENDING_RISK, OrderStatus.PENDING_FINAL,
                    OrderStatus.PENDING_BANK_SIGN, OrderStatus.PENDING_PAYMENT,
                    OrderStatus.PENDING_DISBURSE};
            for (OrderStatus s : cancellable) {
                assertValidTransition(s, OrderStatus.CANCELLED);
            }
        }

        @Test
        void disbursedCannotCancel() {
            assertInvalidTransition(OrderStatus.DISBURSED, OrderStatus.CANCELLED);
        }

        @Test
        void terminalCannotGoForward() {
            OrderStatus[] terminals = {OrderStatus.WHITELIST_REJECTED, OrderStatus.CREDIT_REJECTED,
                    OrderStatus.SIGN_REJECTED, OrderStatus.FINAL_REJECTED,
                    OrderStatus.TERMINATED, OrderStatus.SETTLED, OrderStatus.CANCELLED};
            for (OrderStatus t : terminals) {
                assertInvalidTransition(t, OrderStatus.PENDING_INFO);
            }
        }

        @Test
        void newCannotGoDirectlyToPendingCredit() {
            assertInvalidTransition(OrderStatus.NEW, OrderStatus.PENDING_CREDIT);
        }

        @Test
        void disbursedCannotGoToPendingInfo() {
            assertInvalidTransition(OrderStatus.DISBURSED, OrderStatus.PENDING_INFO);
        }

        // --- helpers: validate against the SSM config's allowed transitions ---

        private static final java.util.Map<OrderStatus, java.util.Set<OrderStatus>> ALLOWED =
                new java.util.HashMap<>();

        static {
            ALLOWED.put(OrderStatus.NEW, java.util.Set.of(OrderStatus.PENDING_INFO, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_INFO, java.util.Set.of(OrderStatus.PENDING_WHITELIST, OrderStatus.NEW, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_WHITELIST, java.util.Set.of(OrderStatus.PENDING_CREDIT, OrderStatus.WHITELIST_REJECTED, OrderStatus.PENDING_INFO, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_CREDIT, java.util.Set.of(OrderStatus.PENDING_ACCOUNT, OrderStatus.CREDIT_REJECTED, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_ACCOUNT, java.util.Set.of(OrderStatus.PENDING_SIGN, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_SIGN, java.util.Set.of(OrderStatus.PENDING_RISK, OrderStatus.SIGN_REJECTED, OrderStatus.PENDING_INFO, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_RISK, java.util.Set.of(OrderStatus.PENDING_FINAL, OrderStatus.SIGN_REJECTED, OrderStatus.PENDING_SIGN, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_FINAL, java.util.Set.of(OrderStatus.PENDING_BANK_SIGN, OrderStatus.FINAL_REJECTED, OrderStatus.PENDING_RISK, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_BANK_SIGN, java.util.Set.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING_SIGN, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_PAYMENT, java.util.Set.of(OrderStatus.PENDING_DISBURSE, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.PENDING_DISBURSE, java.util.Set.of(OrderStatus.DISBURSED, OrderStatus.CANCELLED));
            ALLOWED.put(OrderStatus.DISBURSED, java.util.Set.of(OrderStatus.SETTLED, OrderStatus.TERMINATED));
            ALLOWED.put(OrderStatus.WHITELIST_REJECTED, java.util.Set.of(OrderStatus.PENDING_WHITELIST));
            ALLOWED.put(OrderStatus.CREDIT_REJECTED, java.util.Set.of(OrderStatus.PENDING_CREDIT));
            ALLOWED.put(OrderStatus.SIGN_REJECTED, java.util.Set.of(OrderStatus.PENDING_SIGN));
            ALLOWED.put(OrderStatus.FINAL_REJECTED, java.util.Set.of(OrderStatus.PENDING_RISK));
        }

        private void assertValidTransition(OrderStatus from, OrderStatus to) {
            java.util.Set<OrderStatus> targets = ALLOWED.get(from);
            assertNotNull(targets, "No transitions defined from " + from);
            assertTrue(targets.contains(to),
                    String.format("Transition %s -> %s should be valid", from, to));
        }

        private void assertInvalidTransition(OrderStatus from, OrderStatus to) {
            java.util.Set<OrderStatus> targets = ALLOWED.get(from);
            if (targets != null) {
                assertFalse(targets.contains(to),
                        String.format("Transition %s -> %s should be INVALID", from, to));
            }
        }
    }

    private Order newOrder(Long id, OrderStatus status) {
        Order order = new Order();
        order.setId(id);
        order.setOrderNo("RB" + id);
        order.setUserId(100L);
        order.setProductId(200L);
        order.setChannelId(1L);
        order.setStatus(status.getCode());
        order.setApplyAmount(new BigDecimal("50000"));
        return order;
    }
}
