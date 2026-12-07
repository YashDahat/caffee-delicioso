package com.webappfoundation.site.orderahead;

import com.webappfoundation.security.CurrentUser;
import com.webappfoundation.site.common.SiteValidation;
import com.webappfoundation.site.common.SiteValidationResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Order ahead: public menu + pickup slots, signed-in validate/prepare. */
@RestController
@RequestMapping("/api/v1/site")
public class SiteOrderAheadController {

    private final OrderAheadService service;

    public SiteOrderAheadController(OrderAheadService service) {
        this.service = service;
    }

    @GetMapping("/menu")
    public OrderAheadService.MenuView menu() {
        return service.menu();
    }

    @GetMapping("/order-ahead/slots")
    public OrderAheadService.SlotsView slots() {
        return service.slots();
    }

    @PostMapping("/order-ahead/validate")
    public SiteValidationResult validate(@CurrentUser Integer userId, @RequestBody OrderAheadService.PickupRequest req) {
        SiteValidation.requireUser(userId);
        return service.validate(req);
    }

    @PostMapping("/order-ahead/prepare")
    public OrderAheadService.PreparedPickup prepare(@CurrentUser Integer userId,
                                                    @RequestBody OrderAheadService.PickupRequest req) {
        return service.prepare(userId, req);
    }
}
