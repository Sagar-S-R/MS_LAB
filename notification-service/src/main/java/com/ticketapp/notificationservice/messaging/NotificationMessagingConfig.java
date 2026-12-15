package com.ticketapp.notificationservice.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class NotificationMessagingConfig {
    public static final String EXCHANGE = "booking.events";
    public static final String QUEUE = "booking.confirmed.notifications";
    public static final String ROUTING_KEY = "booking.confirmed";

    @Bean
    TopicExchange bookingExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue bookingConfirmedQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    Binding bookingConfirmedBinding(Queue bookingConfirmedQueue, TopicExchange bookingExchange) {
        return BindingBuilder.bind(bookingConfirmedQueue).to(bookingExchange).with(ROUTING_KEY);
    }
}
