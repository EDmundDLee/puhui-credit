package com.redbook.channel.infrastructure.mq;

import com.redbook.channel.domain.ChannelAdapter;
import com.redbook.common.event.AccountOpenEvent;
import com.redbook.common.event.BankSignEvent;
import com.redbook.common.event.CreditApplyEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    private final Map<String, ChannelAdapter> adapters;

    public OrderEventConsumer(Map<String, ChannelAdapter> adapters) {
        this.adapters = adapters;
    }

    @RabbitListener(queues = RabbitMQConfig.CHANNEL_QUEUE)
    public void onCreditApply(CreditApplyEvent event) {
        log.info("Received credit apply event: orderId={}, channelId={}, amount={}",
                event.getOrderId(), event.getChannelId(), event.getAmount());
        ChannelAdapter adapter = resolveAdapter(event.getChannelId());
        String url = adapter.buildRedirectUrl("CREDIT", event.getOrderId(),
                Map.of("productId", event.getProductId(), "amount", event.getAmount()));
        log.info("Credit redirect URL generated: {}", url);
    }

    @RabbitListener(queues = RabbitMQConfig.CHANNEL_QUEUE)
    public void onAccountOpen(AccountOpenEvent event) {
        log.info("Received account open event: orderId={}, channelId={}",
                event.getOrderId(), event.getChannelId());
        ChannelAdapter adapter = resolveAdapter(event.getChannelId());
        String url = adapter.buildRedirectUrl("ACCOUNT", event.getOrderId(), Map.of());
        log.info("Account open redirect URL generated: {}", url);
    }

    @RabbitListener(queues = RabbitMQConfig.CHANNEL_QUEUE)
    public void onBankSign(BankSignEvent event) {
        log.info("Received bank sign event: orderId={}, channelId={}",
                event.getOrderId(), event.getChannelId());
        ChannelAdapter adapter = resolveAdapter(event.getChannelId());
        String url = adapter.buildRedirectUrl("BANKSIGN", event.getOrderId(), Map.of());
        log.info("Bank sign redirect URL generated: {}", url);
    }

    private ChannelAdapter resolveAdapter(Long channelId) {
        // TODO: 通过 channelId 查找对应的 ChannelConfig，获取 adapterClass，
        // 从 Spring 容器中获取对应的 ChannelAdapter bean
        // 当前简化：返回第一个适配器
        if (adapters.isEmpty()) {
            throw new RuntimeException("No ChannelAdapter beans found");
        }
        return adapters.values().iterator().next();
    }
}
