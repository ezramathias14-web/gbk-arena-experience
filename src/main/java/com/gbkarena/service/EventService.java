package com.gbkarena.service;

import com.gbkarena.model.Event;
import com.gbkarena.model.EventType;
import com.gbkarena.repository.EventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class EventService {

    private final EventRepository eventRepository;

    public EventService(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    public List<Event> findAll() { return eventRepository.findAllByOrderByEventDateAsc(); }

    public List<Event> findByType(EventType type) {
        return type == null ? findAll() : eventRepository.findByTypeOrderByEventDateAsc(type);
    }

    public List<Event> featured() { return eventRepository.findByFeaturedTrueOrderByEventDateAsc(); }

    public Event getBySlug(String slug) {
        return eventRepository.findBySlug(slug)
                .orElseThrow(() -> new NotFoundException("Event '" + slug + "' tidak ditemukan."));
    }

    public Event getById(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Event #" + id + " tidak ditemukan."));
    }

    /** Parsing parameter ?type=football|concert yang toleran. */
    public static EventType parseType(String type) {
        if (type == null || type.isBlank() || type.equalsIgnoreCase("all")) return null;
        try {
            return EventType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
