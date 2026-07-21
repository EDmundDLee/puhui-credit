package com.redbook.order.domain;

import com.redbook.common.enums.OrderStatus;
import com.redbook.order.application.OrderEventPublisher;
import com.redbook.order.infrastructure.mapper.OrderStateLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.action.Action;
import org.springframework.statemachine.config.EnableStateMachineFactory;
import org.springframework.statemachine.config.StateMachineConfigurerAdapter;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.config.builders.StateMachineConfigurationConfigurer;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.statemachine.listener.StateMachineListenerAdapter;
import org.springframework.statemachine.state.State;

import java.time.LocalDateTime;
import java.util.EnumSet;

@Configuration
@EnableStateMachineFactory
public class OrderStateMachineConfig
        extends StateMachineConfigurerAdapter<OrderStatus, OrderStateMachineEvent> {

    private static final Logger log = LoggerFactory.getLogger(OrderStateMachineConfig.class);

    private final OrderEventPublisher eventPublisher;
    private final OrderStateLogMapper stateLogMapper;

    public OrderStateMachineConfig(OrderEventPublisher eventPublisher,
                                    OrderStateLogMapper stateLogMapper) {
        this.eventPublisher = eventPublisher;
        this.stateLogMapper = stateLogMapper;
    }

    // ---- States ----

    @Override
    public void configure(StateMachineStateConfigurer<OrderStatus, OrderStateMachineEvent> states)
            throws Exception {
        states.withStates()
                .initial(OrderStatus.NEW)
                .end(OrderStatus.WHITELIST_REJECTED)
                .end(OrderStatus.CREDIT_REJECTED)
                .end(OrderStatus.SIGN_REJECTED)
                .end(OrderStatus.FINAL_REJECTED)
                .end(OrderStatus.TERMINATED)
                .end(OrderStatus.SETTLED)
                .states(EnumSet.allOf(OrderStatus.class));
    }

    // ---- Transitions ----

    @Override
    public void configure(StateMachineTransitionConfigurer<OrderStatus, OrderStateMachineEvent> transitions)
            throws Exception {
        transitions
                // 用户操作
                .withExternal()
                    .source(OrderStatus.NEW).target(OrderStatus.PENDING_INFO)
                    .event(OrderStateMachineEvent.SUBMIT_INFO)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_INFO).target(OrderStatus.PENDING_WHITELIST)
                    .event(OrderStateMachineEvent.INFO_COMPLETED)
                    .action(publishWhitelist())
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_SIGN).target(OrderStatus.PENDING_RISK)
                    .event(OrderStateMachineEvent.SIGN_COMPLETED)
                    .action(publishRiskSubmit())
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_SIGN).target(OrderStatus.SIGN_REJECTED)
                    .event(OrderStateMachineEvent.SIGN_REFUSED)
                    .and()

                // 风控
                .withExternal()
                    .source(OrderStatus.PENDING_WHITELIST).target(OrderStatus.PENDING_CREDIT)
                    .event(OrderStateMachineEvent.WHITELIST_APPROVED)
                    .action(publishCreditApply())
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_WHITELIST).target(OrderStatus.WHITELIST_REJECTED)
                    .event(OrderStateMachineEvent.WHITELIST_REJECTED)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_RISK).target(OrderStatus.PENDING_FINAL)
                    .event(OrderStateMachineEvent.RISK_APPROVED)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_RISK).target(OrderStatus.SIGN_REJECTED)
                    .event(OrderStateMachineEvent.RISK_REJECTED)
                    .and()

                // 终审
                .withExternal()
                    .source(OrderStatus.PENDING_FINAL).target(OrderStatus.PENDING_BANK_SIGN)
                    .event(OrderStateMachineEvent.FINAL_APPROVED)
                    .action(publishBankSign())
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_FINAL).target(OrderStatus.FINAL_REJECTED)
                    .event(OrderStateMachineEvent.FINAL_REJECTED)
                    .and()

                // 银行回调
                .withExternal()
                    .source(OrderStatus.PENDING_CREDIT).target(OrderStatus.PENDING_ACCOUNT)
                    .event(OrderStateMachineEvent.CREDIT_APPROVED)
                    .action(publishAccountOpen())
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_CREDIT).target(OrderStatus.CREDIT_REJECTED)
                    .event(OrderStateMachineEvent.CREDIT_REJECTED)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_ACCOUNT).target(OrderStatus.PENDING_SIGN)
                    .event(OrderStateMachineEvent.ACCOUNT_OPENED)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_BANK_SIGN).target(OrderStatus.PENDING_PAYMENT)
                    .event(OrderStateMachineEvent.BANK_SIGN_COMPLETED)
                    .and()

                // 系统内部
                .withExternal()
                    .source(OrderStatus.PENDING_PAYMENT).target(OrderStatus.PENDING_DISBURSE)
                    .event(OrderStateMachineEvent.FEE_PAID)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_DISBURSE).target(OrderStatus.DISBURSED)
                    .event(OrderStateMachineEvent.DISBURSE_COMPLETED)
                    .and()
                .withExternal()
                    .source(OrderStatus.DISBURSED).target(OrderStatus.SETTLED)
                    .event(OrderStateMachineEvent.SETTLE)
                    .and()
                .withExternal()
                    .source(OrderStatus.DISBURSED).target(OrderStatus.TERMINATED)
                    .event(OrderStateMachineEvent.TERMINATE);
    }

    // ---- Configuration ----

    @Override
    public void configure(StateMachineConfigurationConfigurer<OrderStatus, OrderStateMachineEvent> config)
            throws Exception {
        config.withConfiguration()
                .autoStartup(false)          // 手动启动，由 service 控制
                .listener(stateChangeListener());
    }

    // ---- Listener: 状态变更后写审计日志 ----

    @Bean
    public StateMachineListenerAdapter<OrderStatus, OrderStateMachineEvent> stateChangeListener() {
        return new StateMachineListenerAdapter<>() {
            @Override
            public void stateChanged(State<OrderStatus, OrderStateMachineEvent> from,
                                     State<OrderStatus, OrderStateMachineEvent> to) {
                if (from != null && to != null) {
                    log.info("State changed: {} -> {}", from.getId(), to.getId());
                }
            }
        };
    }

    // ---- Actions: 进入目标状态后发布的领域事件 ----

    @Bean
    public Action<OrderStatus, OrderStateMachineEvent> publishWhitelist() {
        return ctx -> {
            Long orderId = ctx.getExtendedState().get("orderId", Long.class);
            String orderNo = ctx.getExtendedState().get("orderNo", String.class);
            Long userId = ctx.getExtendedState().get("userId", Long.class);
            Long productId = ctx.getExtendedState().get("productId", Long.class);
            eventPublisher.publishWhitelistSubmit(orderId, orderNo, userId, productId);
        };
    }

    @Bean
    public Action<OrderStatus, OrderStateMachineEvent> publishCreditApply() {
        return ctx -> {
            Long orderId = ctx.getExtendedState().get("orderId", Long.class);
            String orderNo = ctx.getExtendedState().get("orderNo", String.class);
            Long channelId = ctx.getExtendedState().get("channelId", Long.class);
            Long productId = ctx.getExtendedState().get("productId", Long.class);
            java.math.BigDecimal amount = ctx.getExtendedState().get("amount", java.math.BigDecimal.class);
            eventPublisher.publishCreditApply(orderId, orderNo, channelId, productId, amount);
        };
    }

    @Bean
    public Action<OrderStatus, OrderStateMachineEvent> publishAccountOpen() {
        return ctx -> {
            Long orderId = ctx.getExtendedState().get("orderId", Long.class);
            String orderNo = ctx.getExtendedState().get("orderNo", String.class);
            Long channelId = ctx.getExtendedState().get("channelId", Long.class);
            eventPublisher.publishAccountOpen(orderId, orderNo, channelId, null);
        };
    }

    @Bean
    public Action<OrderStatus, OrderStateMachineEvent> publishRiskSubmit() {
        return ctx -> {
            Long orderId = ctx.getExtendedState().get("orderId", Long.class);
            String orderNo = ctx.getExtendedState().get("orderNo", String.class);
            eventPublisher.publishRiskSubmit(orderId, orderNo, "SIGNED");
        };
    }

    @Bean
    public Action<OrderStatus, OrderStateMachineEvent> publishBankSign() {
        return ctx -> {
            Long orderId = ctx.getExtendedState().get("orderId", Long.class);
            String orderNo = ctx.getExtendedState().get("orderNo", String.class);
            Long channelId = ctx.getExtendedState().get("channelId", Long.class);
            eventPublisher.publishBankSign(orderId, orderNo, channelId);
        };
    }
}
