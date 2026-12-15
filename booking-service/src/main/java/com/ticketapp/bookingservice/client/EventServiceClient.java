package com.ticketapp.bookingservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;

@FeignClient(name = "event-service", url = "${EVENT_SERVICE_URL:http://localhost:8082}")
public interface EventServiceClient {
    @PostMapping("/shows/{showId}/seats/lock")
    SeatLockResponse lockSeats(@PathVariable("showId") Long showId, @RequestBody SeatLockRequest request);

    @PostMapping("/shows/{showId}/seats/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmSeats(@PathVariable("showId") Long showId, @RequestBody SeatLockRequest request);
}
