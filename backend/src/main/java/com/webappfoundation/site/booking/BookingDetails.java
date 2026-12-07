package com.webappfoundation.site.booking;

import com.webappfoundation.site.common.DetailsStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Table/desk booking inputs stored alongside a TABLE_BOOKING order (linked by token → orderId). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_booking_details")
public class BookingDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String token;

    @Column(nullable = false)
    private Integer userId;

    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "details_status", nullable = false, length = 20)
    private DetailsStatus status;

    /** Business day (slots after midnight belong to the previous business day). */
    @Column(name = "booking_day", nullable = false)
    private LocalDate bookingDate;

    /** Wall-clock slot start as chosen ("00:30" = next calendar day). */
    @Column(name = "slot_start", nullable = false)
    private LocalTime slotStart;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Column(nullable = false)
    private int durationMinutes;

    @Column(nullable = false)
    private int partySize;

    @Column(nullable = false, length = 40)
    private String seatingCode;

    @Column(length = 120)
    private String seatingName;

    @Column(name = "guest_name", nullable = false, length = 60)
    private String guestName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(length = 200)
    private String notes;

    private Instant createdAt;
    private Instant updatedAt;
}
