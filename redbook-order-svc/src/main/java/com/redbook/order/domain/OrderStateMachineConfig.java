package com.redbook.order.domain;

import com.redbook.common.enums.OrderStatus;
import com.redbook.order.application.OrderEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.statemachine.action.Action;
import org.springframework.statemachine.config.EnableStateMachineFactory;
import org.springframework.statemachine.config.StateMachineConfigurerAdapter;
import org.springframework.statemachine.config.builders.StateMachineConfigurationConfigurer;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.statemachine.guard.Guard;
import org.springframework.statemachine.listener.StateMachineListenerAdapter;
import org.springframework.statemachine.state.State;

import java.util.EnumSet;

@Configuration
@EnableStateMachineFactory
public class OrderStateMachineConfig
        extends StateMachineConfigurerAdapter<OrderStatus, OrderStateMachineEvent> {

    private static final Logger log = LoggerFactory.getLogger(OrderStateMachineConfig.class);

    private final OrderEventPublisher eventPublisher;

    public OrderStateMachineConfig(OrderEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    // ======================== States ========================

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
                .end(OrderStatus.CANCELLED)
                .states(EnumSet.allOf(OrderStatus.class));
    }

    // ======================== Transitions ========================

    @Override
    public void configure(StateMachineTransitionConfigurer<OrderStatus, OrderStateMachineEvent> transitions)
            throws Exception {
        transitions
                // ==================== 正向 ====================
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

                // 系统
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
                    .event(OrderStateMachineEvent.TERMINATE)
                    .and()

                // ==================== 退回 ====================
                .withExternal()
                    .source(OrderStatus.PENDING_INFO).target(OrderStatus.NEW)
                    .event(OrderStateMachineEvent.INFO_REJECTED)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_WHITELIST).target(OrderStatus.PENDING_INFO)
                    .event(OrderStateMachineEvent.WHITELIST_RETURN)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_SIGN).target(OrderStatus.PENDING_INFO)
                    .event(OrderStateMachineEvent.SIGN_RETURN)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_RISK).target(OrderStatus.PENDING_SIGN)
                    .event(OrderStateMachineEvent.RISK_RETURN)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_FINAL).target(OrderStatus.PENDING_RISK)
                    .event(OrderStateMachineEvent.FINAL_RETURN)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_BANK_SIGN).target(OrderStatus.PENDING_SIGN)
                    .event(OrderStateMachineEvent.BANK_SIGN_RETURN)
                    .and()

                // ==================== 复议 ====================
                .withExternal()
                    .source(OrderStatus.WHITELIST_REJECTED).target(OrderStatus.PENDING_WHITELIST)
                    .event(OrderStateMachineEvent.WHITELIST_RESUBMIT)
                    .action(publishWhitelist())
                    .and()
                .withExternal()
                    .source(OrderStatus.CREDIT_REJECTED).target(OrderStatus.PENDING_CREDIT)
                    .event(OrderStateMachineEvent.CREDIT_RESUBMIT)
                    .action(publishCreditApply())
                    .and()
                .withExternal()
                    .source(OrderStatus.SIGN_REJECTED).target(OrderStatus.PENDING_SIGN)
                    .event(OrderStateMachineEvent.SIGN_RESUBMIT)
                    .and()
                .withExternal()
                    .source(OrderStatus.FINAL_REJECTED).target(OrderStatus.PENDING_RISK)
                    .event(OrderStateMachineEvent.FINAL_RESUBMIT)
                    .and()

                // ==================== 撤销（所有可取消状态 → CANCELLED） ====================
                .withExternal()
                    .source(OrderStatus.NEW).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_INFO).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_WHITELIST).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_CREDIT).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_ACCOUNT).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_SIGN).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_RISK).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_FINAL).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_BANK_SIGN).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_PAYMENT).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL)
                    .and()
                .withExternal()
                    .source(OrderStatus.PENDING_DISBURSE).target(OrderStatus.CANCELLED)
                    .event(OrderStateMachineEvent.USER_CANCEL);
    }

    // ======================== Configuration ========================

    @Override
    public void configure(StateMachineConfigurationConfigurer<OrderStatus, OrderStateMachineEvent> config)
            throws Exception {
        config.withConfiguration()
                .autoStartup(false)
                .listener(stateChangeListener());
    }

    // ======================== Listener ========================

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

    // ======================== Actions: MQ 事件发布 ========================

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
