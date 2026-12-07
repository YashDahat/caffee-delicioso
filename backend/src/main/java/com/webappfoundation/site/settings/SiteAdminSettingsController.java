package com.webappfoundation.site.settings;

import com.webappfoundation.dto.BulkUploadResult;
import lombok.Data;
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

/** Admin: site settings key/value CRUD + bulk upload (ADMIN via /api/v1/admin/**). */
@RestController
@RequestMapping("/api/v1/admin/site/settings")
public class SiteAdminSettingsController {

    private final SiteSettingsService service;

    public SiteAdminSettingsController(SiteSettingsService service) {
        this.service = service;
    }

    @GetMapping
    public List<SiteSetting> list() {
        return service.list();
    }

    @PutMapping("/{key}")
    public SiteSetting upsert(@PathVariable String key, @RequestBody SettingRequest req) {
        return service.upsert(key, req.getValue(), req.getPublicVisible(), req.getLabel());
    }

    @DeleteMapping("/{key}")
    public ResponseEntity<Void> delete(@PathVariable String key) {
        service.delete(key);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/bulk-upload")
    public BulkUploadResult bulkUpload(@RequestParam("file") MultipartFile file) {
        return service.bulkImport(file);
    }

    @Data
    public static class SettingRequest {
        private String value;
        private Boolean publicVisible;
        private String label;
    }
}
