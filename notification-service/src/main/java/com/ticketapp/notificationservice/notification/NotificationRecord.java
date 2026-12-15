package com.ticketapp.notificationservice.notification;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Document(collection = "notifications")
public class NotificationRecord {
    @Id
    private String bookingId;

    private Long userId;
    private Long showId;
    private List<Long> seatIds;
    private Instant createdAt;
    private String message;

    protected NotificationRecord() {
    }

    public NotificationRecord(String bookingId, Long userId, Long showId, List<Long> seatIds, Instant createdAt) {
        this.bookingId = bookingId;
        this.userId = userId;
        this.showId = showId;
        this.seatIds = List.copyOf(seatIds);
        this.createdAt = createdAt;
        this.message = "Booking " + bookingId + " confirmed";
    }

    public String getBookingId() { return bookingId; }
    public Long getUserId() { return userId; }
    public Long getShowId() { return showId; }
    public List<Long> getSeatIds() { return seatIds; }
    public Instant getCreatedAt() { return createdAt; }
    public String getMessage() { return message; }
}
