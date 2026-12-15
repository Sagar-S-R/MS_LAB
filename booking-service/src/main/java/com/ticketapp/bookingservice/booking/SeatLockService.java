package com.ticketapp.bookingservice.booking;

import com.ticketapp.bookingservice.client.EventServiceClient;
import com.ticketapp.bookingservice.client.SeatLockRequest;
import com.ticketapp.bookingservice.client.SeatLockResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
public class SeatLockService {
    private final EventServiceClient eventServiceClient;

    public SeatLockService(EventServiceClient eventServiceClient) {
        this.eventServiceClient = eventServiceClient;
    }

    @CircuitBreaker(name = "eventService", fallbackMethod = "seatLockFallback")
    @TimeLimiter(name = "eventService")
    public CompletableFuture<SeatLockResponse> lock(Long showId, SeatLockRequest request) {
        return CompletableFuture.supplyAsync(() -> {
            SeatLockResponse result = eventServiceClient.lockSeats(showId, request);
            if (result.locked()) {
                eventServiceClient.confirmSeats(showId, request);
            }
            return result;
        });
    }

    private CompletableFuture<SeatLockResponse> seatLockFallback(
            Long showId, SeatLockRequest request, Throwable exception) {
        return CompletableFuture.completedFuture(new SeatLockResponse(false, java.util.List.of(), "Seat check unavailable"));
    }
}
