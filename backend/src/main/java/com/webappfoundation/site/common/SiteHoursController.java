package com.webappfoundation.site.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public opening hours + live open/closed state. */
@RestController
@RequestMapping("/api/v1/site")
public class SiteHoursController {

    private final BusinessHoursService hoursService;

    public SiteHoursController(BusinessHoursService hoursService) {
        this.hoursService = hoursService;
    }

    @GetMapping("/hours")
    public BusinessHoursService.HoursInfo hours() {
        return hoursService.hoursInfo();
    }
}
