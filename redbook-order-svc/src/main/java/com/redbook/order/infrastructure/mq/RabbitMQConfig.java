package com.redbook.order.infrastructure.mq;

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
    public static final String RISK_EXCHANGE = "risk.events";

    public static final String ORDER_QUEUE = "order.q";
    public static final String CHANNEL_QUEUE = "channel.q";
    public static final String RISK_QUEUE = "risk.q";

    public static final String ORDER_DLQ = "order.q.dlq";
    public static final String DLX = "dead.letter.exchange";

    // Dead Letter Exchange
    @Bean
    public TopicExchange deadLetterExchange() {
        return new TopicExchange(DLX);
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(ORDER_DLQ).build();
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with("order.q");
    }

    // Business Exchanges
    @Bean
    public TopicExchange orderExchange() {
        return new TopicExchange(ORDER_EXCHANGE);
    }

    @Bean
    public TopicExchange channelExchange() {
        return new TopicExchange(CHANNEL_EXCHANGE);
    }

    @Bean
    public TopicExchange riskExchange() {
        return new TopicExchange(RISK_EXCHANGE);
    }

    // Order Queue (消费 channel.callback.* 和 channel.config.changed 和 risk.result.*)
    @Bean
    public Queue orderQueue() {
        return QueueBuilder.durable(ORDER_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", "order.q")
                .build();
    }

    @Bean
    public Binding orderQueueToChannel() {
        return BindingBuilder.bind(orderQueue()).to(channelExchange()).with("channel.callback.*");
    }

    @Bean
    public Binding orderQueueToChannelConfig() {
        return BindingBuilder.bind(orderQueue()).to(channelExchange()).with("channel.config.changed");
    }

    @Bean
    public Binding orderQueueToRisk() {
        return BindingBuilder.bind(orderQueue()).to(riskExchange()).with("risk.result.*");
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
