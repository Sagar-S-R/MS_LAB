package com.ticketapp.eventservice.api;

import com.ticketapp.eventservice.event.Event;
import com.ticketapp.eventservice.event.EventRepository;
import com.ticketapp.eventservice.seat.SeatStatus;
import com.ticketapp.eventservice.seat.ShowSeat;
import com.ticketapp.eventservice.seat.ShowSeatRepository;
import com.ticketapp.eventservice.show.EventShow;
import com.ticketapp.eventservice.show.EventShowRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class EventService {
    private final EventRepository eventRepository;
    private final EventShowRepository showRepository;
    private final ShowSeatRepository seatRepository;

    public EventService(EventRepository eventRepository, EventShowRepository showRepository,
                        ShowSeatRepository seatRepository) {
        this.eventRepository = eventRepository;
        this.showRepository = showRepository;
        this.seatRepository = seatRepository;
    }

    public List<Event> listEvents() {
        return eventRepository.findAll();
    }

    public Event getEvent(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
    }

    public Event createEvent(EventRequests.EventRequest request) {
        return eventRepository.save(new Event(request.title().trim(), request.description(), request.category().trim()));
    }

    public Event updateEvent(Long id, EventRequests.EventRequest request) {
        Event event = getEvent(id);
        event.update(request.title().trim(), request.description(), request.category().trim());
        return eventRepository.save(event);
    }

    public void deleteEvent(Long id) {
        eventRepository.delete(getEvent(id));
    }

    @Transactional
    public EventShow createShow(Long eventId, ShowRequests.ShowRequest request) {
        getEvent(eventId);
        EventShow show = showRepository.save(new EventShow(eventId, request.venue().trim(), request.startsAt()));
        for (int i = 1; i <= request.seatCount(); i++) {
            seatRepository.save(new ShowSeat(show.getId(), "S" + i));
        }
        return show;
    }

    public List<EventShow> listShows(Long eventId) {
        getEvent(eventId);
        return showRepository.findByEventIdOrderByStartsAt(eventId);
    }

    public EventShow getShow(Long showId) {
        return showRepository.findById(showId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Show not found"));
    }

    public List<SeatRequests.SeatResponse> listSeats(Long showId) {
        getShow(showId);
        Instant now = Instant.now();
        return seatRepository.findByShowIdOrderBySeatNumber(showId).stream()
                .map(seat -> seatResponse(seat, now))
                .toList();
    }

    @Transactional
    public SeatRequests.LockResponse lockSeats(Long showId, SeatRequests.LockRequest request) {
        getShow(showId);
        List<Long> seatIds = request.seatIds().stream().distinct().toList();
        if (seatIds.size() != request.seatIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate seat id");
        }

        List<ShowSeat> seats = seatRepository.findByIdIn(seatIds);
        if (seats.size() != seatIds.size() || seats.stream().anyMatch(seat -> !seat.getShowId().equals(showId))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Seat does not belong to this show");
        }

        Instant now = Instant.now();
        if (seats.stream().anyMatch(seat -> seat.isLockedByOther(request.bookingId(), now))) {
            return new SeatRequests.LockResponse(false, seats.stream().map(seat -> seatResponse(seat, now)).toList(),
                    "One or more seats are unavailable");
        }

        Instant expiresAt = now.plusSeconds(600);
        seats.forEach(seat -> seat.lock(request.bookingId(), expiresAt));
        return new SeatRequests.LockResponse(true, seats.stream().map(seat -> seatResponse(seat, now)).toList(), "Seats locked");
    }

    @Transactional
    public void confirmSeats(Long showId, SeatRequests.ConfirmRequest request) {
        getShow(showId);
        List<Long> seatIds = request.seatIds().stream().distinct().toList();
        if (seatIds.size() != request.seatIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate seat id");
        }
        List<ShowSeat> seats = seatRepository.findByIdIn(seatIds);
        if (seats.size() != seatIds.size() || seats.stream().anyMatch(seat -> !seat.getShowId().equals(showId))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Seat does not belong to this show");
        }
        try {
            seats.forEach(seat -> seat.confirm(request.bookingId()));
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage());
        }
    }

    @Transactional
    public void releaseSeats(Long showId, String bookingId) {
        getShow(showId);
        seatRepository.findByShowIdOrderBySeatNumber(showId).stream()
                .filter(seat -> bookingId.equals(seat.getLockedBy()))
                .forEach(seat -> seat.release(bookingId));
    }

    private SeatRequests.SeatResponse seatResponse(ShowSeat seat, Instant now) {
        boolean available = seat.isAvailableAt(now);
        String status = available ? SeatStatus.AVAILABLE.name() : seat.getStatus().name();
        return new SeatRequests.SeatResponse(seat.getId(), seat.getSeatNumber(), status, available);
    }
}
