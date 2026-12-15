package com.ticketapp.eventservice.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class EventRequests {
    private EventRequests() {
    }

    public record EventRequest(
            @NotBlank @Size(max = 160) String title,
            @Size(max = 2000) String description,
            @NotBlank @Size(max = 80) String category) {
    }
}
