package com.webappfoundation.site.booking;

import com.webappfoundation.dto.BulkUploadResult;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Admin (ADMIN via /api/v1/admin/**): seating options, blackout days, and the bookings list. */
@RestController
@RequestMapping("/api/v1/admin/site")
public class SiteAdminBookingController {

    private final SeatingAdminService adminService;
    private final BookingService bookingService;

    public SiteAdminBookingController(SeatingAdminService adminService, BookingService bookingService) {
        this.adminService = adminService;
        this.bookingService = bookingService;
    }

    @GetMapping("/seating")
    public List<BookingService.SeatingView> listSeating() {
        return adminService.listSeating();
    }

    @PostMapping("/seating")
    public BookingService.SeatingView createSeating(@RequestBody SeatingAdminService.SeatingRequest req) {
        return adminService.create(req);
    }

    @PutMapping("/seating/{id}")
    public BookingService.SeatingView updateSeating(@PathVariable Long id,
                                                    @RequestBody SeatingAdminService.SeatingRequest req) {
        return adminService.update(id, req);
    }

    @DeleteMapping("/seating/{id}")
    public ResponseEntity<Void> deleteSeating(@PathVariable Long id) {
        adminService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/seating/bulk-upload")
    public BulkUploadResult bulkSeating(@RequestParam("file") MultipartFile file) {
        return adminService.bulkImportSeating(file);
    }

    @GetMapping("/blackouts")
    public List<BlackoutDate> listBlackouts() {
        return adminService.listBlackouts();
    }

    @PostMapping("/blackouts")
    public BlackoutDate createBlackout(@RequestBody SeatingAdminService.BlackoutRequest req) {
        return adminService.createBlackout(req);
    }

    @DeleteMapping("/blackouts/{id}")
    public ResponseEntity<Void> deleteBlackout(@PathVariable Long id) {
        adminService.deleteBlackout(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/blackouts/bulk-upload")
    public BulkUploadResult bulkBlackouts(@RequestParam("file") MultipartFile file) {
        return adminService.bulkImportBlackouts(file);
    }

    @GetMapping("/bookings")
    public List<BookingService.AdminBookingView> bookings(@RequestParam(required = false) String date) {
        return bookingService.adminList(date);
    }
}
