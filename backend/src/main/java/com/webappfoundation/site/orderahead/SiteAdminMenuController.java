package com.webappfoundation.site.orderahead;

import com.webappfoundation.dto.BulkUploadResult;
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

/** Admin: cafe menu flags over foundation Products (product CRUD itself stays at /api/v1/admin/products). */
@RestController
@RequestMapping("/api/v1/admin/site")
public class SiteAdminMenuController {

    private final OrderAheadService service;

    public SiteAdminMenuController(OrderAheadService service) {
        this.service = service;
    }

    @GetMapping("/menu-flags")
    public List<OrderAheadService.FlagsView> list() {
        return service.listFlags();
    }

    @PutMapping("/menu-flags/{productId}")
    public OrderAheadService.FlagsView update(@PathVariable Long productId,
                                              @RequestBody OrderAheadService.FlagsRequest req) {
        return service.updateFlags(productId, req);
    }

    @PostMapping("/menu-flags/bulk-upload")
    public BulkUploadResult bulkUpload(@RequestParam("file") MultipartFile file) {
        return service.bulkImportFlags(file);
    }

    @GetMapping("/pickups")
    public List<OrderAheadService.AdminPickupView> pickups() {
        return service.adminList();
    }
}
