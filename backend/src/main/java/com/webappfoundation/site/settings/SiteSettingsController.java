package com.webappfoundation.site.settings;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Public site facts (only non-blank, public settings). */
@RestController
@RequestMapping("/api/v1/site")
public class SiteSettingsController {

    private final SiteSettingsService service;

    public SiteSettingsController(SiteSettingsService service) {
        this.service = service;
    }

    @GetMapping("/settings")
    public Map<String, String> settings() {
        return service.publicSettings();
    }
}
