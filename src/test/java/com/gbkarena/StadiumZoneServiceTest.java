package com.gbkarena;

import com.gbkarena.service.StadiumZoneService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Klik di zona visual harus masuk ke tribun geografis yang benar. */
class StadiumZoneServiceTest {

    private final StadiumZoneService zones = new StadiumZoneService();

    @ParameterizedTest(name = "({0}, {1}, {2}) -> {3}")
    @CsvSource({
            // tepat di belakang gawang selalu North / South, bukan East / West
            "0, 20, -110, NORTH",
            "30, 5, -70, NORTH",
            "-30, 30, -100, NORTH",
            "10, 20, 100, SOUTH",
            "-33, 5, 70, SOUTH",
            // sisi panjang
            "90, 20, 0, EAST",
            "70, 5, 40, EAST",
            "-95, 30, 5, WEST",
            // sudut: lebih jauh melewati garis samping daripada garis gawang -> sisi panjang
            "60, 10, -70, EAST",
            "-62, 30, 75, WEST",
            // tribun bawah barat
            "-65, 6, 3, VVIP",
            "-65, 6, -15, VVIP",
            "-65, 6, 30, VIP",
            "-65, 6, -44, VIP",
            // tribun atas barat di dekat garis tengah tetap West Stand
            "-95, 30, 3, WEST"
    })
    void classifiesByGeography(double x, double y, double z, String expected) {
        assertEquals(expected, zones.classify(x, y, z));
    }
}
