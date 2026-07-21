package com.redbook.order.infrastructure.mq;

import com.redbook.common.enums.OrderStatus;
import com.redbook.common.enums.TriggerSource;
import com.redbook.common.event.ChannelCallbackEvent;
import com.redbook.common.event.RiskDecisionEvent;
import com.redbook.order.application.OrderApplicationService;
import com.redbook.order.domain.Order;
import com.redbook.order.domain.OrderRepository;
import com.redbook.order.infrastructure.mapper.OrderEventDedupMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ChannelCallbackConsumer {

    private static final Logger log = LoggerFactory.getLogger(ChannelCallbackConsumer.class);

    private final OrderApplicationService orderApplicationService;
    private final OrderRepository orderRepository;
    private final OrderEventDedupMapper dedupMapper;

    public ChannelCallbackConsumer(OrderApplicationService orderApplicationService,
                                   OrderRepository orderRepository,
                                   OrderEventDedupMapper dedupMapper) {
        this.orderApplicationService = orderApplicationService;
        this.orderRepository = orderRepository;
        this.dedupMapper = dedupMapper;
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_QUEUE)
    public void onChannelCallback(ChannelCallbackEvent event) {
        // 幂等去重
        String eventKey = event.getOrderId() + "_" + event.getRoutingKey();
        int inserted = dedupMapper.insertIgnore(event.getOrderId(), eventKey);
        if (inserted == 0) {
            log.warn("Duplicate event ignored: {}", eventKey);
            return;
        }

        Order order = orderRepository.findById(event.getOrderId())
                .orElseThrow(() -> new RuntimeException("Order not found: " + event.getOrderId()));

        // 根据银行回调结果映射状态
        OrderStatus targetStatus = switch (event.getAction().toUpperCase()) {
            case "CREDIT" -> "PASS".equals(event.getResult())
                    ? OrderStatus.PENDING_ACCOUNT : OrderStatus.CREDIT_REJECTED;
            case "ACCOUNT" -> OrderStatus.PENDING_SIGN;
            case "BANKSIGN" -> OrderStatus.PENDING_PAYMENT;
            default -> throw new IllegalArgumentException("Unknown action: " + event.getAction());
        };

        orderApplicationService.transition(order, targetStatus, TriggerSource.CHANNEL_CALLBACK, event.getChannelData());
        log.info("Callback processed: orderId={}, action={}, result={}", event.getOrderId(), event.getAction(), event.getResult());
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_QUEUE)
    public void onRiskDecision(RiskDecisionEvent event) {
        String eventKey = event.getOrderId() + "_risk_" + event.getType();
        int inserted = dedupMapper.insertIgnore(event.getOrderId(), eventKey);
        if (inserted == 0) {
            log.warn("Duplicate risk event ignored: {}", eventKey);
            return;
        }

        Order order = orderRepository.findById(event.getOrderId())
                .orElseThrow(() -> new RuntimeException("Order not found: " + event.getOrderId()));

        OrderStatus targetStatus = "PASS".equals(event.getResult())
                ? switch (event.getType().toUpperCase()) {
                    case "WHITELIST" -> OrderStatus.PENDING_CREDIT;
                    case "RISK" -> OrderStatus.PENDING_FINAL;
                    default -> throw new IllegalArgumentException("Unknown decision type: " + event.getType());
                }
                : switch (event.getType().toUpperCase()) {
                    case "WHITELIST" -> OrderStatus.WHITELIST_REJECTED;
                    case "RISK" -> OrderStatus.SIGN_REJECTED;
                    default -> throw new IllegalArgumentException("Unknown decision type: " + event.getType());
                };

        orderApplicationService.transition(order, targetStatus, TriggerSource.RISK, event.getReason());
        log.info("Risk decision processed: orderId={}, type={}, result={}", event.getOrderId(), event.getType(), event.getResult());
    }
}
