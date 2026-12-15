package com.ticketapp.eventservice.api;

import com.ticketapp.eventservice.event.Event;
import com.ticketapp.eventservice.show.EventShow;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/events")
public class EventController {
    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public List<Event> listEvents() { return eventService.listEvents(); }

    @GetMapping("/{id}")
    public Event getEvent(@PathVariable Long id) { return eventService.getEvent(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Event createEvent(@Valid @RequestBody EventRequests.EventRequest request) {
        return eventService.createEvent(request);
    }

    @PutMapping("/{id}")
    public Event updateEvent(@PathVariable Long id, @Valid @RequestBody EventRequests.EventRequest request) {
        return eventService.updateEvent(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEvent(@PathVariable Long id) { eventService.deleteEvent(id); }

    @GetMapping("/{eventId}/shows")
    public List<EventShow> listShows(@PathVariable Long eventId) { return eventService.listShows(eventId); }

    @PostMapping("/{eventId}/shows")
    @ResponseStatus(HttpStatus.CREATED)
    public EventShow createShow(@PathVariable Long eventId, @Valid @RequestBody ShowRequests.ShowRequest request) {
        return eventService.createShow(eventId, request);
    }
}
