package com.webappfoundation.site.group;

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

/** A ₹0 "request" item for team orders & gatherings (sellable type "GROUP_PACKAGE", workflow GROUP_REQUEST). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_group_package")
public class GroupPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private int minHeadcount;

    @Column(nullable = false)
    private int maxHeadcount;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(nullable = false)
    private int sortOrder;

    @Column(length = 40)
    private String workflowCode;

    private String imageUrl;

    private Instant createdAt;
    private Instant updatedAt;
}
