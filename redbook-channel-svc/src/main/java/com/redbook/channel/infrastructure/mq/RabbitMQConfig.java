package com.redbook.channel.infrastructure.mq;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String ORDER_EXCHANGE = "order.events";
    public static final String CHANNEL_EXCHANGE = "channel.events";
    public static final String CHANNEL_QUEUE = "channel.q";

    @Bean
    public TopicExchange orderExchange() { return new TopicExchange(ORDER_EXCHANGE); }

    @Bean
    public TopicExchange channelExchange() { return new TopicExchange(CHANNEL_EXCHANGE); }

    @Bean
    public Queue channelQueue() {
        return QueueBuilder.durable(CHANNEL_QUEUE).build();
    }

    @Bean
    public Binding channelQueueToCreditApply() {
        return BindingBuilder.bind(channelQueue()).to(orderExchange()).with("order.biz.credit.apply");
    }

    @Bean
    public Binding channelQueueToAccountOpen() {
        return BindingBuilder.bind(channelQueue()).to(orderExchange()).with("order.biz.account.open");
    }

    @Bean
    public Binding channelQueueToBankSign() {
        return BindingBuilder.bind(channelQueue()).to(orderExchange()).with("order.biz.banksign.submit");
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter());
        return template;
    }
}
