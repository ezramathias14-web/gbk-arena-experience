package com.gbkarena.repository;

import com.gbkarena.model.Event;
import com.gbkarena.model.EventType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findAllByOrderByEventDateAsc();
    List<Event> findByTypeOrderByEventDateAsc(EventType type);
    List<Event> findByFeaturedTrueOrderByEventDateAsc();
    Optional<Event> findBySlug(String slug);
}
