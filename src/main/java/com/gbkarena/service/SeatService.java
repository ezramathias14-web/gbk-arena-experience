package com.gbkarena.service;

import com.gbkarena.dto.SeatDto;
import com.gbkarena.dto.SectionDto;
import com.gbkarena.dto.SectionSeatsDto;
import com.gbkarena.model.Seat;
import com.gbkarena.model.SeatStatus;
import com.gbkarena.model.StadiumSection;
import com.gbkarena.repository.SeatRepository;
import com.gbkarena.repository.StadiumSectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional(readOnly = true)
public class SeatService {

    private final SeatRepository seatRepository;
    private final StadiumSectionRepository sectionRepository;
    private final FormatService fmt;

    public SeatService(SeatRepository seatRepository, StadiumSectionRepository sectionRepository, FormatService fmt) {
        this.seatRepository = seatRepository;
        this.sectionRepository = sectionRepository;
        this.fmt = fmt;
    }

    public List<StadiumSection> sections() { return sectionRepository.findAllByOrderBySortOrderAsc(); }

    public StadiumSection section(String code) {
        return sectionRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new NotFoundException("Kategori tribun '" + code + "' tidak ditemukan."));
    }

    /** Daftar kategori + sisa kursi untuk satu event (eventId null = tanpa info ketersediaan). */
    public List<SectionDto> sectionSummaries(Long eventId) {
        Map<String, Long> available = eventId == null ? Map.of() : availableBySection(eventId);
        return sections().stream()
                .map(s -> SectionDto.of(s, available.getOrDefault(s.getCode(), eventId == null ? (long) s.getCapacity() : 0L),
                        fmt.rupiah(s.getPrice())))
                .toList();
    }

    public Map<String, Long> availableBySection(Long eventId) {
        Map<String, Long> result = new HashMap<>();
        for (Object[] row : seatRepository.countByStatus(eventId)) {
            if (row[1] == SeatStatus.AVAILABLE) {
                result.put((String) row[0], (Long) row[2]);
            }
        }
        return result;
    }

    public long totalAvailable(Long eventId) {
        return seatRepository.countByEventIdAndStatus(eventId, SeatStatus.AVAILABLE);
    }

    /** Seat map lengkap untuk satu kategori, dikelompokkan per blok dan baris. */
    public SectionSeatsDto seatMap(Long eventId, String sectionCode) {
        StadiumSection section = section(sectionCode);
        List<Seat> seats = seatRepository.findForSection(eventId, section.getCode());

        Map<String, Map<String, List<SeatDto>>> grouped = new TreeMap<>(SeatService::compareBlock);
        long available = 0;
        for (Seat s : seats) {
            if (s.getStatus() == SeatStatus.AVAILABLE) available++;
            grouped.computeIfAbsent(s.getBlockCode(), k -> new TreeMap<>())
                    .computeIfAbsent(s.getRowLabel(), k -> new ArrayList<>())
                    .add(SeatDto.of(s));
        }

        List<SectionSeatsDto.Block> blocks = new ArrayList<>();
        grouped.forEach((block, rows) -> {
            List<SectionSeatsDto.Row> rowList = new ArrayList<>();
            rows.forEach((label, list) -> {
                list.sort(Comparator.comparingInt(SeatDto::number));
                rowList.add(new SectionSeatsDto.Row(label, list));
            });
            blocks.add(new SectionSeatsDto.Block(block, rowList));
        });
        return new SectionSeatsDto(SectionDto.of(section, available, fmt.rupiah(section.getPrice())), blocks);
    }

    /** Urutkan "W2" sebelum "W10". */
    private static int compareBlock(String a, String b) {
        String pa = a.replaceAll("\\d", ""), pb = b.replaceAll("\\d", "");
        if (!pa.equals(pb)) return pa.compareTo(pb);
        return Integer.compare(Integer.parseInt(a.replaceAll("\\D", "")), Integer.parseInt(b.replaceAll("\\D", "")));
    }
}
