package com.webappfoundation.site.suggestion;

import com.webappfoundation.dto.BulkUploadResult;
import com.webappfoundation.security.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Suggestions: signed-in submit + mine, public acted-on list, admin triage + bulk upload. */
@RestController
public class SiteSuggestionController {

    private final SuggestionService service;

    public SiteSuggestionController(SuggestionService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/site/suggestions")
    public SuggestionService.SubmitResult submit(@CurrentUser Integer userId,
                                                 @RequestBody SuggestionService.SuggestionRequest req) {
        return service.submit(userId, req);
    }

    @GetMapping("/api/v1/site/suggestions/mine")
    public List<SuggestionService.SuggestionView> mine(@CurrentUser Integer userId) {
        return service.mine(userId);
    }

    @GetMapping("/api/v1/site/suggestions/acted-on")
    public List<SuggestionService.PublicIdea> actedOn() {
        return service.actedOn();
    }

    @GetMapping("/api/v1/admin/site/suggestions")
    public List<SuggestionService.SuggestionView> all() {
        return service.all();
    }

    @PutMapping("/api/v1/admin/site/suggestions/{id}")
    public SuggestionService.SuggestionView update(@PathVariable Long id,
                                                   @RequestBody SuggestionService.AdminUpdateRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/api/v1/admin/site/suggestions/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/admin/site/suggestions/bulk-upload")
    public BulkUploadResult bulkUpload(@RequestParam("file") MultipartFile file) {
        return service.bulkImport(file);
    }
}
