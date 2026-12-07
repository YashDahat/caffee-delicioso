package com.webappfoundation.site.booking;

import com.webappfoundation.site.common.DetailsStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingDetailsRepository extends JpaRepository<BookingDetails, Long> {

    Optional<BookingDetails> findByToken(String token);

    Optional<BookingDetails> findFirstByOrderId(Long orderId);

    List<BookingDetails> findByBookingDateAndSeatingCodeAndStatus(LocalDate bookingDate, String seatingCode,
                                                                  DetailsStatus status);

    List<BookingDetails> findByBookingDateAndStatusOrderByStartAtAsc(LocalDate bookingDate, DetailsStatus status);

    List<BookingDetails> findByUserIdAndStatusOrderByStartAtAsc(Integer userId, DetailsStatus status);

    List<BookingDetails> findByStatusOrderByStartAtDesc(DetailsStatus status);
}
