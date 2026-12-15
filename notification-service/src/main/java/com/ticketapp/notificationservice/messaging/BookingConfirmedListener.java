package com.ticketapp.notificationservice.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketapp.notificationservice.notification.NotificationRecord;
import com.ticketapp.notificationservice.notification.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class BookingConfirmedListener {
    private static final Logger log = LoggerFactory.getLogger(BookingConfirmedListener.class);

    private final ObjectMapper objectMapper;
    private final NotificationRepository notificationRepository;

    public BookingConfirmedListener(ObjectMapper objectMapper, NotificationRepository notificationRepository) {
        this.objectMapper = objectMapper;
        this.notificationRepository = notificationRepository;
    }

    @RabbitListener(queues = NotificationMessagingConfig.QUEUE)
    public void onBookingConfirmed(Message message) throws IOException {
        BookingConfirmed event = objectMapper.readValue(message.getBody(), BookingConfirmed.class);
        NotificationRecord record = notificationRepository.save(new NotificationRecord(
                event.bookingId(), event.userId(), event.showId(), event.seatIds(), event.confirmedAt()));
        log.info("Fake email sent for booking {} to user {}", record.getBookingId(), record.getUserId());
    }
}
