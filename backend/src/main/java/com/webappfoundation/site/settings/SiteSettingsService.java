package com.webappfoundation.site.settings;

import com.webappfoundation.dto.BulkUploadResult;
import com.webappfoundation.service.AuditService;
import com.webappfoundation.service.SpreadsheetParser;
import com.webappfoundation.site.common.SiteValidation;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class SiteSettingsService {

    private static final Pattern KEY = Pattern.compile("^[A-Za-z][A-Za-z0-9_.-]{1,79}$");

    private final SiteSettingRepository repository;
    private final AuditService auditService;
    private final SpreadsheetParser spreadsheetParser;

    public SiteSettingsService(SiteSettingRepository repository, AuditService auditService,
                               SpreadsheetParser spreadsheetParser) {
        this.repository = repository;
        this.auditService = auditService;
        this.spreadsheetParser = spreadsheetParser;
    }

    /** Public, non-blank settings as a flat key → value map. */
    public Map<String, String> publicSettings() {
        Map<String, String> out = new LinkedHashMap<>();
        for (SiteSetting s : repository.findAllByOrderBySettingKeyAsc()) {
            if (s.isPublicVisible() && s.getSettingValue() != null && !s.getSettingValue().isBlank()) {
                out.put(s.getSettingKey(), s.getSettingValue());
            }
        }
        return out;
    }

    public List<SiteSetting> list() {
        return repository.findAllByOrderBySettingKeyAsc();
    }

    @Transactional
    public SiteSetting upsert(String key, String value, Boolean publicVisible, String label) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Setting key must be 2–80 letters, digits, '_', '.' or '-' and start with a letter");
        }
        if (value != null && value.length() > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Setting value can be at most 1000 characters");
        }
        SiteSetting s = repository.findBySettingKey(key).orElse(null);
        boolean created = s == null;
        if (created) {
            s = SiteSetting.builder().settingKey(key).build();
        }
        s.setSettingValue(SiteValidation.trimToNull(value));
        if (publicVisible != null) {
            s.setPublicVisible(publicVisible);
        }
        if (label != null) {
            s.setLabel(SiteValidation.truncate(label.trim(), 120));
        }
        s.setUpdatedAt(Instant.now());
        SiteSetting saved = repository.save(s);
        auditService.record(created ? "SITE_SETTING_CREATED" : "SITE_SETTING_UPDATED", "SUCCESS", "SITE_SETTING",
                key, "public=" + saved.isPublicVisible());
        return saved;
    }

    @Transactional
    public void delete(String key) {
        SiteSetting s = repository.findBySettingKey(key)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Setting not found"));
        repository.delete(s);
        auditService.record("SITE_SETTING_DELETED", "SUCCESS", "SITE_SETTING", key, null);
    }

    /** Columns: key, value, publicVisible (optional), label (optional). */
    @Transactional
    public BulkUploadResult bulkImport(MultipartFile file) {
        BulkUploadResult result = BulkUploadResult.builder().build();
        int row = 1;
        for (Map<String, String> r : spreadsheetParser.parse(file)) {
            row++;
            String key = SiteValidation.trimToNull(r.get("key"));
            if (key == null || !KEY.matcher(key).matches()) {
                result.addError(row, "key is missing or invalid");
                continue;
            }
            String value = r.get("value");
            if (value != null && value.length() > 1000) {
                result.addError(row, "value longer than 1000 characters");
                continue;
            }
            SiteSetting s = repository.findBySettingKey(key).orElse(SiteSetting.builder().settingKey(key).build());
            s.setSettingValue(SiteValidation.trimToNull(value));
            if (r.get("publicvisible") != null && !r.get("publicvisible").isBlank()) {
                s.setPublicVisible(SiteValidation.parseBool(r.get("publicvisible"), true));
            }
            if (r.get("label") != null && !r.get("label").isBlank()) {
                s.setLabel(SiteValidation.truncate(r.get("label").trim(), 120));
            }
            s.setUpdatedAt(Instant.now());
            repository.save(s);
            result.setCreated(result.getCreated() + 1);
        }
        auditService.record("SITE_SETTING_IMPORTED", "SUCCESS", "SITE_SETTING", null,
                "created=" + result.getCreated() + " failed=" + result.getFailed());
        return result;
    }
}
