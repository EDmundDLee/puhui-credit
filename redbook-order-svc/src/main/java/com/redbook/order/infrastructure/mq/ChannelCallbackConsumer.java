package com.redbook.order.infrastructure.mq;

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

    private final OrderApplicationService orderService;
    private final OrderRepository orderRepository;
    private final OrderEventDedupMapper dedupMapper;

    public ChannelCallbackConsumer(OrderApplicationService orderService,
                                   OrderRepository orderRepository,
                                   OrderEventDedupMapper dedupMapper) {
        this.orderService = orderService;
        this.orderRepository = orderRepository;
        this.dedupMapper = dedupMapper;
    }

    @RabbitListener(queues = RabbitMQConfig.ORDER_QUEUE)
    public void onChannelCallback(ChannelCallbackEvent event) {
        String eventKey = event.getOrderId() + "_" + event.getRoutingKey();
        int inserted = dedupMapper.insertIgnore(event.getOrderId(), eventKey);
        if (inserted == 0) {
            log.warn("Duplicate event ignored: {}", eventKey);
            return;
        }

        Order order = orderRepository.findById(event.getOrderId())
                .orElseThrow(() -> new RuntimeException("Order not found: " + event.getOrderId()));

        // 事件驱动：根据银行回调 action+result 发送对应状态机事件
        switch (event.getAction().toUpperCase()) {
            case "CREDIT" -> {
                if ("PASS".equals(event.getResult())) {
                    orderService.onCreditApproved(order, event.getChannelData());
                } else {
                    orderService.onCreditRejected(order, event.getChannelData());
                }
            }
            case "ACCOUNT" -> orderService.onAccountOpened(order, event.getChannelData());
            case "BANKSIGN" -> orderService.onBankSignCompleted(order, event.getChannelData());
            default -> throw new IllegalArgumentException("Unknown action: " + event.getAction());
        }

        log.info("Callback processed: orderId={}, action={}, result={}",
                event.getOrderId(), event.getAction(), event.getResult());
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

        // 事件驱动：根据风控类型+结果发送对应状态机事件
        boolean passed = "PASS".equals(event.getResult());
        switch (event.getType().toUpperCase()) {
            case "WHITELIST" -> {
                if (passed) orderService.onWhitelistApproved(order, event.getReason());
                else orderService.onWhitelistRejected(order, event.getReason());
            }
            case "RISK" -> {
                if (passed) orderService.onRiskApproved(order, event.getReason());
                else orderService.onRiskRejected(order, event.getReason());
            }
            default -> throw new IllegalArgumentException("Unknown decision type: " + event.getType());
        }

        log.info("Risk decision processed: orderId={}, type={}, result={}",
                event.getOrderId(), event.getType(), event.getResult());
    }
}
