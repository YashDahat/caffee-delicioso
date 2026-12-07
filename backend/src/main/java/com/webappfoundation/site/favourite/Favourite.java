package com.webappfoundation.site.favourite;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** A signed-in customer's saved favourite item (any catalog itemType). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_favourite",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "item_type", "item_id"}))
public class Favourite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "item_type", nullable = false, length = 40)
    private String itemType;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    private Instant createdAt;
}
