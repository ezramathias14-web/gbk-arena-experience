package com.gbkarena.config;

import com.gbkarena.model.*;
import com.gbkarena.repository.EventRepository;
import com.gbkarena.repository.SeatRepository;
import com.gbkarena.repository.StadiumSectionRepository;
import com.gbkarena.repository.UserRepository;
import com.gbkarena.service.PricingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Mengisi database dengan data dummy (fiktif) saat aplikasi pertama kali berjalan:
 * 6 kategori tribun, 6 event (3 football, 3 concert) dan kursi untuk setiap event.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    /** Prefix kode blok per kategori. */
    static final Map<String, String> BLOCK_PREFIX = Map.of(
            "VVIP", "VV", "VIP", "VP", "WEST", "W", "EAST", "E", "NORTH", "N", "SOUTH", "S");

    /** Persentase kursi yang sudah "terjual" pada data demo. */
    private static final Map<String, Integer> SOLD_PERCENT = Map.of(
            "VVIP", 35, "VIP", 30, "WEST", 25, "EAST", 22, "NORTH", 18, "SOUTH", 18);

    /** Nama tampilan & info gate per kategori (juga disinkronkan ke database yang sudah ada). */
    static final Map<String, String[]> SECTION_META = Map.of(
            "VVIP", new String[]{"VVIP Royal Box", "Gate 1 · Royal Lounge"},
            "VIP", new String[]{"VIP Executive", "Gate 2 & 7 · Executive Wing"},
            "WEST", new String[]{"West Stand", "Gate 3 & 4 · Tribun Barat"},
            "EAST", new String[]{"East Stand", "Gate 8 & 9 · Tribun Timur"},
            "NORTH", new String[]{"North Stand", "Gate 5 & 6 · Tribun Utara"},
            "SOUTH", new String[]{"South Stand", "Gate 10 & 11 · Tribun Selatan"});

    /** Foto asli berlisensi bebas (Wikimedia Commons, CC0 / Public Domain) per event - lihat images/photos/CREDITS.txt. */
    static final Map<String, String> EVENT_PHOTOS = Map.of(
            "jakarta-thunder-vs-surabaya-sharks", "/images/photos/gbk-night.jpg",
            "garuda-xi-vs-pacific-mariners", "/images/photos/gbk-match-night.jpg",
            "bandung-lions-vs-medan-eagles", "/images/photos/gbk-aerial-day.jpg",
            "aurora-skies-nusantara-night", "/images/photos/concert-crowd-night.jpg",
            "neon-archipelago-festival", "/images/photos/festival-stage.jpg",
            "suara-senja-symphony", "/images/photos/gbk-night-wide.jpg");

    private final StadiumSectionRepository sectionRepository;
    private final EventRepository eventRepository;
    private final SeatRepository seatRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** Akun demo untuk presentasi (data uji, bukan akun sungguhan). */
    static final String DEMO_EMAIL = "demo@gbkarena.test";
    static final String DEMO_PASSWORD = "demo12345";

    public DataSeeder(StadiumSectionRepository sectionRepository, EventRepository eventRepository,
                      SeatRepository seatRepository, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        this.sectionRepository = sectionRepository;
        this.eventRepository = eventRepository;
        this.seatRepository = seatRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (sectionRepository.count() > 0) {
            syncSectionMeta(sectionRepository.findAll());
            syncEventPhotos(eventRepository.findAll());
            ensureDemoAccount();
            log.info("Data sudah ada di database, seeding dilewati.");
            return;
        }
        long start = System.currentTimeMillis();
        List<StadiumSection> sections = seedSections();
        List<Event> events = seedEvents();
        int seatCount = 0;
        for (Event e : events) seatCount += seedSeats(e, sections);
        ensureDemoAccount();
        log.info("Seeding selesai: {} kategori, {} event, {} kursi ({} ms)",
                sections.size(), events.size(), seatCount, System.currentTimeMillis() - start);
    }

    /** Pakai foto asli untuk event (juga memperbarui database lama yang masih menunjuk poster SVG). */
    private void syncEventPhotos(List<Event> events) {
        events.forEach(e -> {
            String photo = EVENT_PHOTOS.get(e.getSlug());
            if (photo != null) e.setPosterUrl(photo);
        });
        eventRepository.saveAll(events);
    }

    /** Akun demo dengan password (juga untuk database lama yang belum punya kolom password). */
    private void ensureDemoAccount() {
        User demo = userRepository.findByEmailIgnoreCase(DEMO_EMAIL)
                .orElseGet(() -> new User("Demo User", DEMO_EMAIL, "081234567890"));
        if (!demo.isRegistered()) {
            demo.setPasswordHash(passwordEncoder.encode(DEMO_PASSWORD));
            userRepository.save(demo);
        }
    }

    /** Pastikan nama & info gate terbaru juga berlaku untuk database lama (ddl-auto=update). */
    private void syncSectionMeta(List<StadiumSection> sections) {
        sections.forEach(s -> {
            String[] meta = SECTION_META.get(s.getCode());
            if (meta != null) { s.setName(meta[0]); s.setGateInfo(meta[1]); }
        });
        sectionRepository.saveAll(sections);
    }

    private List<StadiumSection> seedSections() {
        var p = PricingService.PRICE_LIST;
        List<StadiumSection> list = List.of(
                new StadiumSection("VVIP", "VVIP", "#D4AF37", p.get("VVIP"), 2, 6, 12,
                        "Tribun Barat bawah, tepat di tengah garis lapangan. Kursi empuk, akses lounge eksklusif.", true, 1),
                new StadiumSection("VIP", "VIP", "#F2C94C", p.get("VIP"), 3, 8, 14,
                        "Tribun Barat bawah, mengapit area VVIP. Pandangan sejajar garis tengah.", true, 2),
                new StadiumSection("WEST", "West Stand", "#2F80ED", p.get("WEST"), 4, 10, 16,
                        "Tribun Barat (sisi panjang). Tribun utama dengan pandangan menyamping lapangan.", false, 3),
                new StadiumSection("EAST", "East Stand", "#27AE60", p.get("EAST"), 4, 10, 16,
                        "Tribun Timur (sisi panjang), berhadapan langsung dengan tribun utama.", false, 4),
                new StadiumSection("NORTH", "North Stand", "#EB5757", p.get("NORTH"), 3, 10, 16,
                        "Tribun Utara di belakang gawang. Area suporter dengan atmosfer paling meriah.", false, 5),
                new StadiumSection("SOUTH", "South Stand", "#9B51E0", p.get("SOUTH"), 3, 10, 16,
                        "Tribun Selatan di belakang gawang, dekat pintu masuk utama kawasan GBK.", false, 6));
        syncSectionMeta(list);
        return sectionRepository.findAllByOrderBySortOrderAsc();
    }

    private List<Event> seedEvents() {
        String t = "/images/teams/";
        Event e1 = Event.football("jakarta-thunder-vs-surabaya-sharks", "Jakarta Thunder FC vs Surabaya Sharks",
                "Liga Nusantara 2026/27 - Pekan 15", "Jakarta Thunder FC", "Surabaya Sharks",
                t + "jakarta-thunder.svg", t + "surabaya-sharks.svg", LocalDateTime.of(2026, 12, 19, 19, 30),
                "Derby panas pemuncak klasemen Liga Nusantara. Jakarta Thunder menjamu Surabaya Sharks "
                        + "di bawah lampu malam Stadion Utama GBK.");
        e1.setFeatured(true);

        Event e2 = Event.football("garuda-xi-vs-pacific-mariners", "Garuda XI vs Pacific Mariners",
                "Nusantara Champions Cup - Final", "Garuda XI", "Pacific Mariners",
                t + "garuda-xi.svg", t + "pacific-mariners.svg", LocalDateTime.of(2027, 1, 23, 20, 0),
                "Partai final turnamen persahabatan antarbenua. Saksikan Garuda XI berjuang merebut trofi di kandang sendiri.");
        e2.setFeatured(true);

        Event e3 = Event.football("bandung-lions-vs-medan-eagles", "Bandung Lions vs Medan Eagles",
                "Liga Nusantara 2026/27 - Pekan 20", "Bandung Lions", "Medan Eagles",
                t + "bandung-lions.svg", t + "medan-eagles.svg", LocalDateTime.of(2027, 2, 14, 16, 0),
                "Laga netral di GBK antara dua tim dengan basis suporter terbesar. Sore yang penuh koreografi tribun.");

        Event c1 = Event.concert("aurora-skies-nusantara-night", "Aurora Skies - Nusantara Night Tour",
                "Aurora Skies", "Pop / Synthwave", null /* foto: EVENT_PHOTOS */,
                "End stage di sisi Utara dengan catwalk menuju tengah lapangan", "NORTH", "16.00 WIB",
                LocalDateTime.of(2027, 1, 9, 19, 0),
                "Tur dunia Aurora Skies singgah di Jakarta dengan produksi panggung LED 360 derajat dan pertunjukan drone.");
        c1.setFeatured(true);

        Event c2 = Event.concert("neon-archipelago-festival", "Neon Archipelago Festival 2027",
                "Neon Archipelago (Various Artists)", "EDM / Electronic", null /* foto: EVENT_PHOTOS */,
                "Center stage 360 derajat di tengah lapangan", "CENTER", "15.00 WIB",
                LocalDateTime.of(2027, 3, 6, 18, 0),
                "Festival musik elektronik terbesar di Asia Tenggara (fiktif) dengan 12 DJ, laser show, dan kembang api.");
        c2.setFeatured(true);

        Event c3 = Event.concert("suara-senja-symphony", "Suara Senja Symphony Night",
                "Suara Senja Orchestra", "Orkestra / Pop Nusantara", null /* foto: EVENT_PHOTOS */,
                "End stage di sisi Selatan", "SOUTH", "17.30 WIB",
                LocalDateTime.of(2027, 2, 27, 19, 30),
                "Konser orkestra 120 musisi membawakan lagu-lagu pop Nusantara lintas generasi.");

        List<Event> events = List.of(e1, c1, e2, e3, c3, c2);
        syncEventPhotos(events);
        return eventRepository.findAllByOrderByEventDateAsc();
    }

    private int seedSeats(Event event, List<StadiumSection> sections) {
        Random random = new Random(event.getSlug().hashCode()); // deterministik agar demo konsisten
        List<Seat> batch = new ArrayList<>();
        for (StadiumSection s : sections) {
            int soldPct = SOLD_PERCENT.getOrDefault(s.getCode(), 20);
            for (int b = 1; b <= s.getBlockCount(); b++) {
                String block = BLOCK_PREFIX.get(s.getCode()) + b;
                for (int r = 0; r < s.getRowsPerBlock(); r++) {
                    String row = String.valueOf((char) ('A' + r));
                    for (int n = 1; n <= s.getSeatsPerRow(); n++) {
                        Seat seat = new Seat(event, s, block, row, n);
                        if (random.nextInt(100) < soldPct) seat.setStatus(SeatStatus.BOOKED);
                        batch.add(seat);
                    }
                }
            }
        }
        seatRepository.saveAll(batch);
        return batch.size();
    }
}
