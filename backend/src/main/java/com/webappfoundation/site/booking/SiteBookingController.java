package com.webappfoundation.site.booking;

import com.webappfoundation.security.CurrentUser;
import com.webappfoundation.site.common.SiteValidation;
import com.webappfoundation.site.common.SiteValidationResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Table & desk booking: public seating/availability + signed-in validate/prepare. */
@RestController
@RequestMapping("/api/v1/site")
public class SiteBookingController {

    private final BookingService bookingService;

    public SiteBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/seating")
    public List<BookingService.SeatingView> seating() {
        return bookingService.publicSeating();
    }

    @GetMapping("/seating/availability")
    public BookingService.AvailabilityView availability(@RequestParam String date, @RequestParam String seatingCode,
                                                        @RequestParam(required = false) Integer partySize,
                                                        @RequestParam(required = false) Integer durationMinutes) {
        return bookingService.availability(date, seatingCode, partySize, durationMinutes);
    }

    @GetMapping("/seating/free-now")
    public BookingService.FreeNowView freeNow() {
        return bookingService.freeNow();
    }

    @PostMapping("/bookings/validate")
    public SiteValidationResult validate(@CurrentUser Integer userId, @RequestBody BookingService.BookingRequest req) {
        SiteValidation.requireUser(userId);
        return bookingService.validate(req);
    }

    @PostMapping("/bookings/prepare")
    public BookingService.PreparedDetails prepare(@CurrentUser Integer userId,
                                                  @RequestBody BookingService.BookingRequest req) {
        return bookingService.prepare(userId, req);
    }
}
