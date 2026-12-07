package com.webappfoundation.site.booking;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** A business day on which table/desk bookings are not taken (private event, holiday, maintenance). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_blackout_date")
public class BlackoutDate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "blackout_day", nullable = false, unique = true)
    private LocalDate blackoutDate;

    @Column(name = "blackout_reason", length = 200)
    private String reason;

    private Instant createdAt;
}
