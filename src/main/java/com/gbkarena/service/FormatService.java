package com.gbkarena.service;

import org.springframework.stereotype.Service;

import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Format tampilan Rupiah & tanggal (Bahasa Indonesia).
 * Dipakai di Thymeleaf sebagai ${@fmt.rupiah(x)}.
 */
@Service("fmt")
public class FormatService {

    private static final Locale ID = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", ID);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", ID);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH.mm", ID);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH.mm", ID);

    public String rupiah(long amount) {
        NumberFormat nf = NumberFormat.getIntegerInstance(ID);
        return "Rp" + nf.format(amount);
    }

    public String date(LocalDateTime dt) { return dt == null ? "-" : dt.format(DATE); }
    public String shortDate(LocalDateTime dt) { return dt == null ? "-" : dt.format(SHORT_DATE); }
    public String time(LocalDateTime dt) { return dt == null ? "-" : dt.format(TIME) + " WIB"; }
    public String dateTime(LocalDateTime dt) { return dt == null ? "-" : dt.format(DATE_TIME) + " WIB"; }

    public String day(LocalDateTime dt) { return dt == null ? "" : String.valueOf(dt.getDayOfMonth()); }
    public String month(LocalDateTime dt) {
        return dt == null ? "" : dt.format(DateTimeFormatter.ofPattern("MMM", ID)).toUpperCase(ID);
    }

    public String paymentLabel(String method) {
        if (method == null) return "-";
        return switch (method) {
            case "VIRTUAL_ACCOUNT" -> "Virtual Account (Simulasi)";
            case "E_WALLET" -> "E-Wallet (Simulasi)";
            case "CREDIT_CARD" -> "Kartu Kredit (Simulasi)";
            default -> method;
        };
    }
}
