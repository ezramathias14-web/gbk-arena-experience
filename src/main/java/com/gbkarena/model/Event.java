package com.gbkarena.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "event")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    @Column(nullable = false, length = 160)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventType type;

    @Column(nullable = false)
    private LocalDateTime eventDate;

    @Column(length = 1000)
    private String description;

    private boolean featured;

    /** Gambar utama kartu event (poster konser / banner pertandingan). */
    private String posterUrl;

    // ---- Football ----
    private String competition;
    private String homeTeam;
    private String awayTeam;
    private String homeLogoUrl;
    private String awayLogoUrl;

    // ---- Concert ----
    private String artist;
    private String genre;
    /** Deskripsi layout panggung, mis. "End stage - Utara". */
    private String stageLayout;
    private String gateOpenTime;
    /** Posisi panggung untuk 3D: NORTH, SOUTH atau CENTER. */
    private String stagePosition;

    protected Event() { }

    public static Event football(String slug, String title, String competition, String homeTeam, String awayTeam,
                                 String homeLogo, String awayLogo, LocalDateTime date, String description) {
        Event e = new Event();
        e.slug = slug;
        e.title = title;
        e.type = EventType.FOOTBALL;
        e.competition = competition;
        e.homeTeam = homeTeam;
        e.awayTeam = awayTeam;
        e.homeLogoUrl = homeLogo;
        e.awayLogoUrl = awayLogo;
        e.eventDate = date;
        e.description = description;
        return e;
    }

    public static Event concert(String slug, String title, String artist, String genre, String poster,
                                String stageLayout, String stagePosition, String gateOpen, LocalDateTime date,
                                String description) {
        Event e = new Event();
        e.slug = slug;
        e.title = title;
        e.type = EventType.CONCERT;
        e.artist = artist;
        e.genre = genre;
        e.posterUrl = poster;
        e.stageLayout = stageLayout;
        e.stagePosition = stagePosition;
        e.gateOpenTime = gateOpen;
        e.eventDate = date;
        e.description = description;
        return e;
    }

    public boolean isFootball() { return type == EventType.FOOTBALL; }
    public boolean isConcert() { return type == EventType.CONCERT; }

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getTitle() { return title; }
    public EventType getType() { return type; }
    public LocalDateTime getEventDate() { return eventDate; }
    public String getDescription() { return description; }
    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean featured) { this.featured = featured; }
    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }
    public String getCompetition() { return competition; }
    public String getHomeTeam() { return homeTeam; }
    public String getAwayTeam() { return awayTeam; }
    public String getHomeLogoUrl() { return homeLogoUrl; }
    public String getAwayLogoUrl() { return awayLogoUrl; }
    public String getArtist() { return artist; }
    public String getGenre() { return genre; }
    public String getStageLayout() { return stageLayout; }
    public String getGateOpenTime() { return gateOpenTime; }
    public String getStagePosition() { return stagePosition; }
}
