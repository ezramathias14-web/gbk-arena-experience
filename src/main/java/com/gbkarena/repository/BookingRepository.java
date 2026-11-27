package com.gbkarena.repository;

import com.gbkarena.model.Booking;
import com.gbkarena.model.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByBookingCode(String bookingCode);

    boolean existsByBookingCode(String bookingCode);

    List<Booking> findByStatusAndExpiresAtBefore(BookingStatus status, LocalDateTime time);

    @Query("""
           select b from Booking b join b.user u
           where lower(u.email) = lower(:email) and b.status = com.gbkarena.model.BookingStatus.PAID
           order by b.paidAt desc
           """)
    List<Booking> findPaidByEmail(@Param("email") String email);
}
