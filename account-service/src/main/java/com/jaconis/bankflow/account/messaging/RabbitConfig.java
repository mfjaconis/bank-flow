package com.jaconis.bankflow.account.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    @Bean
    TopicExchange bankingEventsExchange() {
        return new TopicExchange(BankingMessaging.EXCHANGE, true, false);
    }

    @Bean
    Queue transferRequestedDlq() {
        return QueueBuilder.durable(BankingMessaging.QUEUE_ACCOUNT_TRANSFER_REQUESTED_DLQ).build();
    }

    @Bean
    Queue transferRequestedQueue() {
        return QueueBuilder.durable(BankingMessaging.QUEUE_ACCOUNT_TRANSFER_REQUESTED)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", BankingMessaging.QUEUE_ACCOUNT_TRANSFER_REQUESTED_DLQ)
                .build();
    }

    @Bean
    Binding transferRequestedBinding(Queue transferRequestedQueue, TopicExchange bankingEventsExchange) {
        return BindingBuilder.bind(transferRequestedQueue)
                .to(bankingEventsExchange)
                .with(BankingMessaging.RK_TRANSFER_REQUESTED);
    }

    @Bean
    MessageConverter jacksonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        typeMapper.addTrustedPackages("*");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }
}
