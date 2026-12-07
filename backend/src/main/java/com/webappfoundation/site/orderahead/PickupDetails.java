package com.webappfoundation.site.orderahead;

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
import java.time.LocalDateTime;

/** Order-ahead inputs stored alongside an ORDER_AHEAD order (linked by token → orderId). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_pickup_details")
public class PickupDetails {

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

    @Enumerated(EnumType.STRING)
    @Column(name = "pickup_mode", nullable = false, length = 20)
    private PickupMode mode;

    @Column(nullable = false)
    private boolean asap;

    /** Local (Asia/Kolkata) pickup time for PICKUP; null for TABLE. */
    @Column(name = "pickup_at")
    private LocalDateTime pickupAt;

    @Column(name = "table_no")
    private Integer tableNo;

    @Column(name = "guest_name", nullable = false, length = 60)
    private String guestName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(length = 140)
    private String note;

    private Instant createdAt;
    private Instant updatedAt;
}
