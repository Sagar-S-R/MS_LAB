package com.ticketapp.bookingservice.client;

import java.util.List;

public record SeatLockRequest(String bookingId, List<Long> seatIds) {
}
