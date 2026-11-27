package com.gbkarena.dto;

import java.util.List;

/** Informasi lokasi venue + tautan Google Maps (dibangun oleh VenueService). */
public record VenueInfo(String name, String address, double latitude, double longitude,
                        String mapEmbedUrl, String satelliteEmbedUrl, String mapsUrl, String directionsUrl,
                        List<AccessPoint> accessPoints) {

    /**
     * Titik di sekitar GBK.
     * @param category STADIUM, TRANSIT, PARKING atau FOOD (untuk filter di halaman)
     */
    public record AccessPoint(String category, String type, String icon, String name, String address,
                              String description, String mapsUrl, String embedUrl, String directionsUrl) { }

    /** Hasil pencarian rute / info sekitar. */
    public record SearchResult(String query, String embedUrl, String mapsSearchUrl, List<AccessPoint> places) { }
}
