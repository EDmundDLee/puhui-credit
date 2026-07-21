package com.redbook.order.domain;

import com.redbook.common.enums.OrderStatus;
import com.redbook.common.enums.TriggerSource;
import com.redbook.common.exception.BizException;
import com.redbook.common.exception.ErrorCode;
import com.redbook.order.infrastructure.mapper.OrderStateLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.persist.StateMachinePersister;
import org.springframework.statemachine.support.DefaultStateMachineContext;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 订单状态机服务 —— 封装 Spring State Machine，
 * 对外暴露 fireEvent(order, event, source, detail)
 */
@Service
public class OrderStateMachineService {

    private static final Logger log = LoggerFactory.getLogger(OrderStateMachineService.class);

    private final StateMachineFactory<OrderStatus, OrderStateMachineEvent> factory;
    private final OrderStateLogMapper stateLogMapper;

    public OrderStateMachineService(StateMachineFactory<OrderStatus, OrderStateMachineEvent> factory,
                                     OrderStateLogMapper stateLogMapper) {
        this.factory = factory;
        this.stateLogMapper = stateLogMapper;
    }

    /**
     * 向订单状态机发送事件，驱动状态流转
     *
     * @param order   订单聚合根
     * @param event   状态机事件
     * @param source  触发来源（审计用）
     * @param detail  触发详情（审计用）
     * @return 转换后的新状态
     */
    public OrderStatus fireEvent(Order order, OrderStateMachineEvent event,
                                  TriggerSource source, String detail) {
        OrderStatus fromStatus = OrderStatus.valueOf(order.getStatus());

        // 1. 创建状态机并恢复到当前状态
        StateMachine<OrderStatus, OrderStateMachineEvent> sm = factory.getStateMachine(
                "order-" + order.getId());
        sm.stopReactively().block();
        sm.getStateMachineAccessor()
                .doWithAllRegions(access -> access.resetStateMachineReactively(
                        new DefaultStateMachineContext<>(fromStatus, null, null, null)).block());

        // 2. 设置扩展状态（供 action 使用）
        sm.getExtendedState().getVariables().put("orderId", order.getId());
        sm.getExtendedState().getVariables().put("orderNo", order.getOrderNo());
        sm.getExtendedState().getVariables().put("userId", order.getUserId());
        sm.getExtendedState().getVariables().put("productId", order.getProductId());
        sm.getExtendedState().getVariables().put("channelId", order.getChannelId());
        sm.getExtendedState().getVariables().put("amount", order.getApplyAmount());

        // 3. 启动状态机
        sm.startReactively().block();

        // 4. 发送事件
        Message<OrderStateMachineEvent> message = MessageBuilder
                .withPayload(event)
                .setHeader("orderId", order.getId())
                .build();

        boolean accepted = sm.sendEvent(message);
        if (!accepted) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION,
                    String.format("Event [%s] rejected at state [%s] (source: %s)", event, fromStatus, source));
        }

        // 5. 读取新状态
        OrderStatus toStatus = sm.getState().getId();

        // 6. 停止状态机
        sm.stopReactively().block();

        // 7. 更新订单状态
        String oldStatus = order.getStatus();
        order.changeStatus(toStatus.getCode());
        if (toStatus.isTerminal()) {
            order.terminate(toStatus.getCode(), "trigger by " + source.getCode());
        }

        // 8. 写审计日志
        writeStateLog(order, oldStatus, toStatus.getCode(), source, detail);

        log.info("State transition: orderId={}, {} -> {}, event={}, source={}",
                order.getId(), fromStatus, toStatus, event, source);

        return toStatus;
    }

    private void writeStateLog(Order order, String fromStatus, String toStatus,
                                TriggerSource source, String detail) {
        stateLogMapper.insertLog(order.getId(), order.getOrderNo(),
                fromStatus, toStatus, source.getCode(), detail, null, LocalDateTime.now());
    }
}
