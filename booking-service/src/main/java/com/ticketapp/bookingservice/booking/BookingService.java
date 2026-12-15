package com.ticketapp.bookingservice.booking;

import com.ticketapp.bookingservice.client.SeatLockRequest;
import com.ticketapp.bookingservice.client.SeatLockResponse;
import com.ticketapp.bookingservice.messaging.BookingConfirmed;
import com.ticketapp.bookingservice.messaging.BookingEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class BookingService {
    private final BookingRepository bookingRepository;
    private final SeatLockService seatLockService;
    private final BookingEventPublisher eventPublisher;

    public BookingService(BookingRepository bookingRepository, SeatLockService seatLockService,
                         BookingEventPublisher eventPublisher) {
        this.bookingRepository = bookingRepository;
        this.seatLockService = seatLockService;
        this.eventPublisher = eventPublisher;
    }

    public Booking create(Long userId, BookingRequest request) {
        List<Long> seatIds = request.seatIds().stream().distinct().toList();
        if (seatIds.size() != request.seatIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate seat id");
        }
        Booking booking = bookingRepository.save(new Booking(userId, request.showId(), seatIds));
        SeatLockResponse lockResult = seatLockService.lock(
                booking.getShowId(), new SeatLockRequest(booking.getId(), booking.getSeatIds())).join();
        if (lockResult.locked()) {
            booking.confirm();
            booking = bookingRepository.save(booking);
            eventPublisher.publish(new BookingConfirmed(
                    booking.getId(), booking.getUserId(), booking.getShowId(), booking.getSeatIds(), Instant.now()));
        }
        return booking;
    }

    public List<Booking> findForUser(Long userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public Booking getForUser(String bookingId, Long userId) {
        return bookingRepository.findById(bookingId)
                .filter(booking -> booking.getUserId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
    }
}
