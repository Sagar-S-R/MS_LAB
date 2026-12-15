package com.ticketapp.eventservice.show;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventShowRepository extends JpaRepository<EventShow, Long> {
    List<EventShow> findByEventIdOrderByStartsAt(Long eventId);
}
