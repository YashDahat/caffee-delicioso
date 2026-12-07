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

import java.math.BigDecimal;
import java.time.Instant;

/** A bookable kind of seat (work desk, quiet corner, group lounge, outdoor table). Sellable type "SEATING" at ₹0. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_seating_option")
public class SeatingOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private int minParty;

    @Column(nullable = false)
    private int maxParty;

    /** How many of this seating exist, i.e. concurrent bookings allowed per slot. */
    @Column(nullable = false)
    private int capacityPerSlot;

    @Column(nullable = false)
    private boolean workFriendly;

    /** Longest booking allowed (240 = the 4h "work session", desks only). */
    @Column(nullable = false)
    private int maxDurationMinutes;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(nullable = false)
    private int sortOrder;

    @Column(length = 40)
    private String workflowCode;

    @Column(nullable = false)
    @Builder.Default
    private BigDecimal price = BigDecimal.ZERO;

    private String imageUrl;

    private Instant createdAt;
    private Instant updatedAt;
}
