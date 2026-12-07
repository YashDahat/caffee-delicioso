package com.webappfoundation.site.settings;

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

/** A small key/value site fact (work Wi-Fi, sockets, quiet hours, WhatsApp number, Swiggy link). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site_setting")
public class SiteSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "setting_key", nullable = false, unique = true, length = 80)
    private String settingKey;

    @Column(name = "setting_value", length = 1000)
    private String settingValue;

    @Column(name = "setting_label", length = 120)
    private String label;

    /** Only public settings with a non-blank value are served by the public endpoint. */
    @Column(name = "public_visible", nullable = false)
    @Builder.Default
    private boolean publicVisible = true;

    private Instant updatedAt;
}
