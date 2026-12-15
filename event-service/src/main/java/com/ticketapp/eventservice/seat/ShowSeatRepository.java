package com.ticketapp.eventservice.seat;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {
    List<ShowSeat> findByShowIdOrderBySeatNumber(Long showId);
    List<ShowSeat> findByIdIn(Collection<Long> ids);
    long countByShowIdAndStatus(Long showId, SeatStatus status);
}
