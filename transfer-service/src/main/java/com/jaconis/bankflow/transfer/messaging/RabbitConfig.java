package com.jaconis.bankflow.transfer.messaging;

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
    Queue transferStatusDlq() {
        return QueueBuilder.durable(BankingMessaging.QUEUE_TRANSFER_STATUS_DLQ).build();
    }

    @Bean
    Queue transferStatusQueue() {
        return QueueBuilder.durable(BankingMessaging.QUEUE_TRANSFER_STATUS)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", BankingMessaging.QUEUE_TRANSFER_STATUS_DLQ)
                .build();
    }

    @Bean
    Binding transferCompletedBinding(Queue transferStatusQueue, TopicExchange bankingEventsExchange) {
        return BindingBuilder.bind(transferStatusQueue)
                .to(bankingEventsExchange)
                .with(BankingMessaging.RK_TRANSFER_COMPLETED);
    }

    @Bean
    Binding transferRejectedBinding(Queue transferStatusQueue, TopicExchange bankingEventsExchange) {
        return BindingBuilder.bind(transferStatusQueue)
                .to(bankingEventsExchange)
                .with(BankingMessaging.RK_TRANSFER_REJECTED);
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
