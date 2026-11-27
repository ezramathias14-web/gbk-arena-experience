package com.gbkarena.service;

import org.springframework.stereotype.Service;

/**
 * Menentukan kategori tribun dari posisi geografis sebuah titik di stadion (meter, tampak atas).
 *
 * Sistem koordinat (sama dengan model 3D): +X = Timur, -X = Barat, -Z = Utara, +Z = Selatan,
 * titik (0,0,0) = titik tengah lapangan, Y = ketinggian. Lapangan 68 x 105 m memanjang Utara-Selatan.
 *
 * Aturan:
 *  1. Garis batas ditarik diagonal 45 derajat dari tiap sudut lapangan. Jika titik lebih jauh melewati
 *     garis gawang daripada garis samping, titik berada di BELAKANG GAWANG -> NORTH (z<0) / SOUTH (z>0).
 *  2. Selainnya berada di sisi panjang -> EAST (x>0) / WEST (x<0).
 *  3. Di sisi Barat tribun bawah (y <= 14 m): |z| <= 16 m -> VVIP, |z| <= 45 m -> VIP.
 * Aturan yang sama dipakai classifyPoint() di static/js/stadium-layout.js.
 */
@Service
public class StadiumZoneService {

    public static final double HALF_WIDTH = 34.0;
    public static final double HALF_LENGTH = 52.5;
    public static final double LOWER_TIER_MAX_Y = 14.0;
    public static final double VVIP_MAX_Z = 16.0;
    public static final double VIP_MAX_Z = 45.0;

    public String classify(double x, double y, double z) {
        double endExcess = Math.abs(z) - HALF_LENGTH;
        double sideExcess = Math.abs(x) - HALF_WIDTH;
        if (endExcess > sideExcess) {
            return z < 0 ? "NORTH" : "SOUTH";
        }
        if (x > 0) {
            return "EAST";
        }
        if (y <= LOWER_TIER_MAX_Y) {
            if (Math.abs(z) <= VVIP_MAX_Z) return "VVIP";
            if (Math.abs(z) <= VIP_MAX_Z) return "VIP";
        }
        return "WEST";
    }
}
