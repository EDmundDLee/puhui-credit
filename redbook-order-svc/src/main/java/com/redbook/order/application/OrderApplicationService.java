package com.redbook.order.application;

import com.redbook.common.enums.OrderStatus;
import com.redbook.common.enums.TriggerSource;
import com.redbook.common.exception.BizException;
import com.redbook.common.exception.ErrorCode;
import com.redbook.order.domain.Order;
import com.redbook.order.domain.OrderRepository;
import com.redbook.order.domain.OrderStateMachine;
import com.redbook.order.infrastructure.mapper.OrderStateLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
public class OrderApplicationService {

    private static final Logger log = LoggerFactory.getLogger(OrderApplicationService.class);

    private final OrderRepository orderRepository;
    private final OrderStateMachine stateMachine;
    private final OrderStateLogMapper stateLogMapper;
    private final OrderEventPublisher eventPublisher;

    public OrderApplicationService(OrderRepository orderRepository,
                                   OrderStateMachine stateMachine,
                                   OrderStateLogMapper stateLogMapper,
                                   OrderEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.stateMachine = stateMachine;
        this.stateLogMapper = stateLogMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Order createOrder(Long userId, Long productId, Long channelId, BigDecimal amount) {
        Order order = new Order();
        order.setOrderNo("RB" + System.currentTimeMillis());
        order.setUserId(userId);
        order.setProductId(productId);
        order.setChannelId(channelId);
        order.setStatus(OrderStatus.NEW.getCode());
        order.setApplyAmount(amount);
        orderRepository.save(order);

        writeStateLog(order, null, OrderStatus.NEW.getCode(), TriggerSource.USER, "创建订单");
        log.info("Order created: {}", order.getOrderNo());
        return order;
    }

    @Transactional
    public void transition(Order order, OrderStatus targetStatus, TriggerSource source, String detail) {
        String fromStatus = order.getStatus();
        stateMachine.transition(order, targetStatus, source);
        orderRepository.updateStatus(order, fromStatus);

        writeStateLog(order, fromStatus, targetStatus.getCode(), source, detail);

        // 发布领域事件
        publishEventIfNeeded(order, targetStatus);
    }

    private void publishEventIfNeeded(Order order, OrderStatus targetStatus) {
        switch (targetStatus) {
            case PENDING_CREDIT:
                eventPublisher.publishCreditApply(order.getId(), order.getOrderNo(),
                        order.getChannelId(), order.getProductId(), order.getApplyAmount());
                break;
            case PENDING_ACCOUNT:
                eventPublisher.publishAccountOpen(order.getId(), order.getOrderNo(),
                        order.getChannelId(), order.getCreditNo());
                break;
            case PENDING_BANK_SIGN:
                eventPublisher.publishBankSign(order.getId(), order.getOrderNo(), order.getChannelId());
                break;
            case PENDING_RISK:
                eventPublisher.publishRiskSubmit(order.getId(), order.getOrderNo(), "SIGNED");
                break;
            case PENDING_WHITELIST:
                eventPublisher.publishWhitelistSubmit(order.getId(), order.getOrderNo(),
                        order.getUserId(), order.getProductId());
                break;
            default:
                break;
        }
    }

    public Order findById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(ErrorCode.ORDER_NOT_FOUND));
    }

    private void writeStateLog(Order order, String fromStatus, String toStatus,
                                TriggerSource source, String detail) {
        stateLogMapper.insertLog(order.getId(), order.getOrderNo(),
                fromStatus, toStatus, source.getCode(), detail, null, LocalDateTime.now());
    }
}
