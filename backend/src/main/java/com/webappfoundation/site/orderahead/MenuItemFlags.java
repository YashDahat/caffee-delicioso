package com.webappfoundation.site.orderahead;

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

/** Cafe-specific menu facts for a foundation Product (veg, signature, seasonal window, Marathi name, price confirmed). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_menu_item_flags")
public class MenuItemFlags {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long productId;

    @Column(name = "name_mr", length = 120)
    private String nameMr;

    @Column(nullable = false)
    @Builder.Default
    private boolean veg = true;

    @Column(nullable = false)
    private boolean signature;

    /** Seasonal window as months 1–12 (inclusive, may wrap the year); both null = all year. */
    private Integer seasonalFromMonth;
    private Integer seasonalToMonth;

    /** False while the price is a placeholder the owner has not confirmed. */
    @Column(nullable = false)
    private boolean priceConfirmed;

    @Column(nullable = false)
    private int sortOrder;

    private Instant updatedAt;
}
