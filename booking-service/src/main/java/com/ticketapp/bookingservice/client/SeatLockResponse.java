package com.ticketapp.bookingservice.client;

import java.util.List;

public record SeatLockResponse(boolean locked, List<Seat> seats, String message) {
    public record Seat(Long id, String seatNumber, String status, boolean available) {
    }
}
