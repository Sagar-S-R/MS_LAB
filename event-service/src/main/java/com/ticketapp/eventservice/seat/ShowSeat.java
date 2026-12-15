package com.ticketapp.eventservice.seat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "show_seats")
public class ShowSeat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "show_id", nullable = false)
    private Long showId;

    @Column(name = "seat_number", nullable = false, length = 16)
    private String seatNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SeatStatus status;

    @Column(name = "locked_by", length = 64)
    private String lockedBy;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Version
    private Long version;

    protected ShowSeat() {
    }

    public ShowSeat(Long showId, String seatNumber) {
        this.showId = showId;
        this.seatNumber = seatNumber;
        this.status = SeatStatus.AVAILABLE;
    }

    public boolean isAvailableAt(Instant now) {
        return status == SeatStatus.AVAILABLE
                || (status == SeatStatus.LOCKED && lockedUntil != null && !lockedUntil.isAfter(now));
    }

    public boolean isLockedByOther(String bookingId, Instant now) {
        return (status == SeatStatus.BOOKED && !bookingId.equals(lockedBy))
                || (status == SeatStatus.LOCKED
                && lockedUntil != null
                && lockedUntil.isAfter(now)
                && !bookingId.equals(lockedBy));
    }

    public void lock(String bookingId, Instant expiresAt) {
        if (status == SeatStatus.BOOKED && bookingId.equals(lockedBy)) {
            return;
        }
        status = SeatStatus.LOCKED;
        lockedBy = bookingId;
        lockedUntil = expiresAt;
    }

    public void confirm(String bookingId) {
        if (status == SeatStatus.BOOKED && bookingId.equals(lockedBy)) {
            return;
        }
        if (status != SeatStatus.LOCKED || !bookingId.equals(lockedBy)) {
            throw new IllegalStateException("Seat is not locked by this booking");
        }
        status = SeatStatus.BOOKED;
        lockedUntil = null;
    }

    public void release(String bookingId) {
        if ((status == SeatStatus.LOCKED || status == SeatStatus.BOOKED) && bookingId.equals(lockedBy)) {
            status = SeatStatus.AVAILABLE;
            lockedBy = null;
            lockedUntil = null;
        }
    }

    public Long getId() { return id; }
    public Long getShowId() { return showId; }
    public String getSeatNumber() { return seatNumber; }
    public SeatStatus getStatus() { return status; }
    public String getLockedBy() { return lockedBy; }
    public Instant getLockedUntil() { return lockedUntil; }
}
