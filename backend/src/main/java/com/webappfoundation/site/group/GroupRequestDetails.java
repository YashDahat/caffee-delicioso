package com.webappfoundation.site.group;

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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/** Team order / gathering request stored alongside a GROUP_REQUEST order, plus the cafe's quote. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_group_request_details")
public class GroupRequestDetails {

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

    @Column(nullable = false, length = 40)
    private String packageCode;

    @Column(length = 120)
    private String packageName;

    @Column(name = "event_day", nullable = false)
    private LocalDate eventDate;

    @Column(name = "event_time", nullable = false)
    private LocalTime eventTime;

    @Column(nullable = false)
    private int headcount;

    @Enumerated(EnumType.STRING)
    @Column(name = "fulfilment_mode", nullable = false, length = 20)
    private GroupFulfilment fulfilment;

    @Column(name = "delivery_address", length = 300)
    private String address;

    @Column(length = 300)
    private String dietaryNotes;

    private BigDecimal budgetPerHead;

    @Column(length = 100)
    private String organisation;

    @Column(name = "contact_name", nullable = false, length = 60)
    private String contactName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(length = 1000)
    private String quoteNote;

    private BigDecimal quoteAmount;

    private Instant quotedAt;

    private Instant createdAt;
    private Instant updatedAt;
}
