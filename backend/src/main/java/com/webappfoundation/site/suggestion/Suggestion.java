package com.webappfoundation.site.suggestion;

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

/** A customer's idea for the cafe. userId is null for rows imported by an admin. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_suggestion")
public class Suggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Integer userId;

    @Column(name = "suggestion_text", nullable = false, length = 500)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(name = "suggestion_category", nullable = false, length = 20)
    private SuggestionCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "suggestion_status", nullable = false, length = 20)
    private SuggestionStatus status;

    @Column(length = 500)
    private String publicNote;

    @Column(nullable = false)
    private boolean showPublic;

    private Instant createdAt;
    private Instant updatedAt;
}
