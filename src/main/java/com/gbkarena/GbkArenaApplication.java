package com.gbkarena;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * GBK ARENA EXPERIENCE - simulasi pemesanan tiket Stadion Utama Gelora Bung Karno.
 * Seluruh logika bisnis (harga, booking, tiket, QR) berjalan di backend Java.
 */
@SpringBootApplication
@EnableScheduling
public class GbkArenaApplication {
    public static void main(String[] args) {
        SpringApplication.run(GbkArenaApplication.class, args);
    }
}
