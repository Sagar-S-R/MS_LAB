package com.ticketapp.eventservice.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ShowRequests {
    private ShowRequests() {
    }

    public record ShowRequest(
            @NotBlank @Size(max = 160) String venue,
            @NotNull Instant startsAt,
            @Min(1) @Max(200) int seatCount) {
    }
}
