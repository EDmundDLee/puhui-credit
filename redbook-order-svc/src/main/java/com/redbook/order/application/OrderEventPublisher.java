package com.redbook.order.application;

import com.redbook.common.event.*;
import com.redbook.order.infrastructure.mq.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class OrderEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public OrderEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishCreditApply(Long orderId, String orderNo, Long channelId, Long productId, BigDecimal amount) {
        CreditApplyEvent event = new CreditApplyEvent();
        fill(event, orderId, orderNo);
        event.setChannelId(channelId);
        event.setProductId(productId);
        event.setAmount(amount);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    public void publishAccountOpen(Long orderId, String orderNo, Long channelId, String creditResult) {
        AccountOpenEvent event = new AccountOpenEvent();
        fill(event, orderId, orderNo);
        event.setChannelId(channelId);
        event.setCreditResult(creditResult);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    public void publishBankSign(Long orderId, String orderNo, Long channelId) {
        BankSignEvent event = new BankSignEvent();
        fill(event, orderId, orderNo);
        event.setChannelId(channelId);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    public void publishWhitelistSubmit(Long orderId, String orderNo, Long userId, Long productId) {
        WhitelistSubmitEvent event = new WhitelistSubmitEvent();
        fill(event, orderId, orderNo);
        event.setUserId(userId);
        event.setProductId(productId);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    public void publishRiskSubmit(Long orderId, String orderNo, String signResult) {
        RiskSubmitEvent event = new RiskSubmitEvent();
        fill(event, orderId, orderNo);
        event.setSignResult(signResult);
        rabbitTemplate.convertAndSend(RabbitMQConfig.ORDER_EXCHANGE, event.getRoutingKey(), event);
    }

    private void fill(OrderEvent event, Long orderId, String orderNo) {
        event.setEventId(UUID.randomUUID().toString());
        event.setOrderId(orderId);
        event.setOrderNo(orderNo);
    }
}
