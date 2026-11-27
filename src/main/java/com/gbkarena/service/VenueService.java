package com.gbkarena.service;

import com.gbkarena.dto.VenueInfo;
import com.gbkarena.dto.VenueInfo.AccessPoint;
import com.gbkarena.dto.VenueInfo.SearchResult;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

/**
 * Data lokasi Stadion Utama GBK, titik transit, parkir & kuliner sekitar, serta tautan Google Maps.
 * Memakai URL publik Google Maps (embed, pencarian, petunjuk arah) sehingga tidak memerlukan API key.
 * Dipakai di Thymeleaf (${@venueService.info()}), GET /api/venue dan GET /api/venue/search.
 */
@Service
public class VenueService {

    static final String NAME = "Stadion Utama Gelora Bung Karno";
    static final String ADDRESS = "Jl. Pintu Satu Senayan, Gelora, Kec. Tanah Abang, Kota Jakarta Pusat, DKI Jakarta 10270";
    static final double LAT = -6.2186;
    static final double LNG = 106.8025;
    static final String AREA = "Gelora Bung Karno Jakarta";

    /** Kata kunci pencarian -> kategori. */
    private static final Map<String, String> KEYWORDS = Map.ofEntries(
            Map.entry("mrt", "TRANSIT"), Map.entry("transjakarta", "TRANSIT"), Map.entry("busway", "TRANSIT"),
            Map.entry("halte", "TRANSIT"), Map.entry("krl", "TRANSIT"), Map.entry("kereta", "TRANSIT"),
            Map.entry("stasiun", "TRANSIT"), Map.entry("transit", "TRANSIT"), Map.entry("bus", "TRANSIT"),
            Map.entry("parkir", "PARKING"), Map.entry("parking", "PARKING"), Map.entry("mobil", "PARKING"),
            Map.entry("motor", "PARKING"), Map.entry("pintu", "PARKING"), Map.entry("gate", "PARKING"),
            Map.entry("makan", "FOOD"), Map.entry("kuliner", "FOOD"), Map.entry("restoran", "FOOD"),
            Map.entry("kafe", "FOOD"), Map.entry("cafe", "FOOD"), Map.entry("kopi", "FOOD"), Map.entry("mall", "FOOD"),
            Map.entry("stadion", "STADIUM"), Map.entry("gbk", "STADIUM"), Map.entry("istora", "STADIUM"));

    private final VenueInfo info;

    public VenueService() {
        String place = NAME + ", Jakarta";
        this.info = new VenueInfo(NAME, ADDRESS, LAT, LNG,
                embed(place, "m", 16), embed(place, "k", 17), search(place), directions(place),
                List.of(
                        point("STADIUM", "Stadion", "S", NAME, ADDRESS,
                                "Venue utama. Pintu masuk tribun sesuai info gate pada tiket.", place),
                        point("STADIUM", "Arena", "S", "Istora Senayan", "Kawasan GBK, Gelora, Tanah Abang, Jakarta Pusat",
                                "Arena indoor di sisi timur stadion, sering dipakai titik kumpul.", "Istora Senayan, Jakarta"),
                        point("STADIUM", "Arena", "S", "Stadion Akuatik GBK", "Kawasan GBK, Gelora, Tanah Abang, Jakarta Pusat",
                                "Kompleks kolam renang di utara stadion utama.", "Stadion Akuatik Gelora Bung Karno"),
                        point("STADIUM", "Taman", "S", "Hutan Kota GBK", "Kawasan GBK, Gelora, Tanah Abang, Jakarta Pusat",
                                "Area hijau untuk menunggu sebelum gerbang dibuka.", "Hutan Kota GBK Jakarta"),
                        point("TRANSIT", "MRT", "M", "Stasiun MRT Istora Mandiri", "Jl. Jenderal Sudirman, Senayan, Kebayoran Baru, Jakarta Selatan",
                                "MRT jalur Lebak Bulus - Bundaran HI, lalu jalan kaki ke kawasan GBK.", "Stasiun MRT Istora Mandiri"),
                        point("TRANSIT", "MRT", "M", "Stasiun MRT Senayan Mastercard", "Jl. Jenderal Sudirman, Senayan, Kebayoran Baru, Jakarta Selatan",
                                "Alternatif dari sisi selatan Jalan Jenderal Sudirman.", "Stasiun MRT Senayan Mastercard"),
                        point("TRANSIT", "TransJakarta", "TJ", "Halte TransJakarta Gelora Bung Karno", "Jl. Jenderal Sudirman, Jakarta",
                                "Koridor 1 (Blok M - Kota).", "Halte TransJakarta Gelora Bung Karno"),
                        point("TRANSIT", "KRL", "K", "Stasiun Palmerah", "Jl. Palmerah Timur, Gelora, Tanah Abang, Jakarta Pusat",
                                "KRL Commuter Line, dekat sisi barat kawasan GBK.", "Stasiun Palmerah Jakarta"),
                        point("PARKING", "Parkir", "P", "Parkir Timur Senayan", "Kawasan GBK, Gelora, Tanah Abang, Jakarta Pusat",
                                "Area parkir kendaraan pribadi. Datang lebih awal saat event besar.", "Parkir Timur Senayan"),
                        point("FOOD", "Kuliner", "K", "fX Sudirman", "Jl. Jenderal Sudirman, Pintu Satu Senayan, Jakarta",
                                "Mal terdekat dari pintu timur, banyak restoran & kafe.", "fX Sudirman Jakarta"),
                        point("FOOD", "Kuliner", "K", "Plaza Senayan", "Jl. Asia Afrika No. 8, Gelora, Tanah Abang, Jakarta Pusat",
                                "Restoran dan food court di sisi selatan kawasan GBK.", "Plaza Senayan Jakarta"),
                        point("FOOD", "Kuliner", "K", "Senayan City", "Jl. Asia Afrika Lot 19, Gelora, Tanah Abang, Jakarta Pusat",
                                "Pusat kuliner & kafe di seberang Plaza Senayan.", "Senayan City Jakarta")));
    }

    public VenueInfo info() { return info; }

    /** Titik per kategori (STADIUM / TRANSIT / PARKING / FOOD); null = semua. */
    public List<AccessPoint> points(String category) {
        if (category == null || category.isBlank() || category.equalsIgnoreCase("ALL")) return info.accessPoints();
        return info.accessPoints().stream().filter(p -> p.category().equalsIgnoreCase(category)).toList();
    }

    /**
     * Pencarian info sekitar GBK. Mencocokkan kata kunci ke kategori/nama titik yang dikurasi,
     * dan membuat peta embed + tautan pencarian Google Maps untuk kueri tersebut di sekitar GBK.
     */
    public SearchResult search(String rawQuery, int limit) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        if (query.isEmpty()) return new SearchResult("", info.mapEmbedUrl(), info.mapsUrl(), info.accessPoints());
        String q = normalize(query);
        Set<String> categories = new HashSet<>();
        KEYWORDS.forEach((k, cat) -> { if (q.contains(k)) categories.add(cat); });
        // "stadion"/"GBK" sering hanya menyebut tujuan ("...terdekat ke Stadion GBK"); abaikan jika ada kategori lain
        if (categories.size() > 1) categories.remove("STADIUM");
        List<String> words = Arrays.stream(q.split("\\s+")).filter(w -> w.length() >= 3).toList();

        List<AccessPoint> matches = info.accessPoints().stream()
                .map(p -> Map.entry(p, score(p, categories, words)))
                .filter(e -> e.getValue() > 0)
                .sorted((a, b) -> b.getValue() - a.getValue())
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
        String mapsQuery = query.toLowerCase(Locale.ROOT).contains("gbk") || q.contains("gelora") ? query : query + " dekat " + AREA;
        return new SearchResult(query, embed(mapsQuery, "m", 15), search(mapsQuery), matches);
    }

    private static int score(AccessPoint p, Set<String> categories, List<String> words) {
        if (!categories.isEmpty() && !categories.contains(p.category())) return 0;   // kueri menyebut kategori -> hanya kategori itu
        int s = categories.contains(p.category()) ? 10 : 0;
        String hay = normalize(p.name() + " " + p.type() + " " + p.description() + " " + p.address());
        for (String w : words) if (hay.contains(w)) s += 3;
        return s;
    }

    private static AccessPoint point(String category, String type, String icon, String name, String address,
                                     String description, String mapsQuery) {
        return new AccessPoint(category, type, icon, name, address, description,
                search(mapsQuery), embed(mapsQuery, "m", 16), directions(mapsQuery));
    }

    static String embed(String query, String type, int zoom) {
        return "https://maps.google.com/maps?q=" + enc(query) + "&t=" + type + "&z=" + zoom + "&ie=UTF8&output=embed";
    }

    static String search(String query) {
        return "https://www.google.com/maps/search/?api=1&query=" + enc(query);
    }

    static String directions(String destination) {
        return "https://www.google.com/maps/dir/?api=1&destination=" + enc(destination) + "&travelmode=transit";
    }

    private static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
}
