package com.ticketapp.eventservice.show;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "shows")
public class EventShow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(nullable = false, length = 160)
    private String venue;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    protected EventShow() {
    }

    public EventShow(Long eventId, String venue, Instant startsAt) {
        this.eventId = eventId;
        this.venue = venue;
        this.startsAt = startsAt;
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public String getVenue() { return venue; }
    public Instant getStartsAt() { return startsAt; }
}
