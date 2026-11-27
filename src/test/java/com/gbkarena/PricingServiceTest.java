package com.gbkarena;

import com.gbkarena.service.BookingException;
import com.gbkarena.service.FormatService;
import com.gbkarena.service.PricingService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Unit test murni (tanpa Spring) untuk perhitungan harga. */
class PricingServiceTest {

    private final PricingService pricing = new PricingService(null, new FormatService());

    @Test
    void priceListMatchesSpecification() {
        assertEquals(2_500_000L, PricingService.PRICE_LIST.get("VVIP"));
        assertEquals(1_500_000L, PricingService.PRICE_LIST.get("VIP"));
        assertEquals(750_000L, PricingService.PRICE_LIST.get("WEST"));
        assertEquals(500_000L, PricingService.PRICE_LIST.get("EAST"));
        assertEquals(350_000L, PricingService.PRICE_LIST.get("NORTH"));
        assertEquals(350_000L, PricingService.PRICE_LIST.get("SOUTH"));
    }

    @Test
    void calculatesSubtotalFeeAndTotal() {
        long[] r = pricing.calculate(750_000L, 3);
        assertEquals(2_250_000L, r[0]);
        assertEquals(112_500L, r[1]);      // 5%
        assertEquals(2_362_500L, r[2]);
    }

    @Test
    void serviceFeeRoundsUp() {
        assertEquals(1L, pricing.serviceFee(1));
        assertEquals(17_500L, pricing.serviceFee(350_000));
    }

    @Test
    void rejectsZeroOrTooManyTickets() {
        assertThrows(BookingException.class, () -> pricing.calculate(350_000L, 0));
        assertThrows(BookingException.class, () -> pricing.calculate(350_000L, PricingService.MAX_TICKETS + 1));
    }

    @Test
    void formatsRupiah() {
        assertEquals("Rp2.500.000", new FormatService().rupiah(2_500_000L));
    }
}
