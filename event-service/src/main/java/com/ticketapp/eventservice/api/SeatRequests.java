package com.ticketapp.eventservice.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class SeatRequests {
    private SeatRequests() {
    }

    public record LockRequest(@NotBlank String bookingId, @NotEmpty List<@NotNull Long> seatIds) {
    }

    public record ConfirmRequest(@NotBlank String bookingId, @NotEmpty List<@NotNull Long> seatIds) {
    }

    public record LockResponse(boolean locked, List<SeatResponse> seats, String message) {
    }

    public record SeatResponse(Long id, String seatNumber, String status, boolean available) {
    }
}
