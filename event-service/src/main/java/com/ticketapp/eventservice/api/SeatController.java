package com.ticketapp.eventservice.api;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/shows/{showId}/seats")
public class SeatController {
    private final EventService eventService;

    public SeatController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public List<SeatRequests.SeatResponse> listSeats(@PathVariable Long showId) {
        return eventService.listSeats(showId);
    }

    @PostMapping("/lock")
    public SeatRequests.LockResponse lock(@PathVariable Long showId, @Valid @RequestBody SeatRequests.LockRequest request) {
        return eventService.lockSeats(showId, request);
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@PathVariable Long showId, @Valid @RequestBody SeatRequests.ConfirmRequest request) {
        eventService.confirmSeats(showId, request);
    }

    @DeleteMapping("/lock/{bookingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable Long showId, @PathVariable String bookingId) {
        eventService.releaseSeats(showId, bookingId);
    }
}
