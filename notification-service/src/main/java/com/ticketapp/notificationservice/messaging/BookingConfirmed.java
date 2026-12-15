package com.ticketapp.notificationservice.messaging;

import java.time.Instant;
import java.util.List;

public record BookingConfirmed(String bookingId, Long userId, Long showId, List<Long> seatIds, Instant confirmedAt) {
}
