package com.gbkarena.repository;

import com.gbkarena.model.Seat;
import com.gbkarena.model.SeatStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    @Query("""
           select s from Seat s
           where s.event.id = :eventId and s.section.code = :sectionCode
           order by s.blockCode, s.rowLabel, s.seatNumber
           """)
    List<Seat> findForSection(@Param("eventId") Long eventId, @Param("sectionCode") String sectionCode);

    @Query("select s from Seat s join fetch s.section join fetch s.event where s.id in :ids")
    List<Seat> findAllWithSectionByIdIn(@Param("ids") Collection<Long> ids);

    /** Baris: [kode section, status, jumlah]. */
    @Query("""
           select s.section.code, s.status, count(s) from Seat s
           where s.event.id = :eventId
           group by s.section.code, s.status
           """)
    List<Object[]> countByStatus(@Param("eventId") Long eventId);

    long countByEventIdAndStatus(Long eventId, SeatStatus status);

    @Modifying
    @Query("update Seat s set s.status = :status where s.id in :ids")
    int updateStatus(@Param("ids") Collection<Long> ids, @Param("status") SeatStatus status);
}
