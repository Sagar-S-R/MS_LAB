package com.ticketapp.bookingservice.booking;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/bookings")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Booking create(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody BookingRequest request) {
        return bookingService.create(userId, request);
    }

    @GetMapping("/me")
    public List<Booking> mine(@RequestHeader("X-User-Id") Long userId) {
        return bookingService.findForUser(userId);
    }

    @GetMapping("/{bookingId}")
    public Booking get(@PathVariable String bookingId, @RequestHeader("X-User-Id") Long userId) {
        return bookingService.getForUser(bookingId, userId);
    }
}
