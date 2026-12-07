package com.webappfoundation.site.booking;

import com.webappfoundation.dto.BulkUploadResult;
import com.webappfoundation.service.AuditService;
import com.webappfoundation.service.SpreadsheetParser;
import com.webappfoundation.site.common.SiteConstants;
import com.webappfoundation.site.common.SiteValidation;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Admin management of seating options and blackout days (audited, with bulk upload). */
@Service
public class SeatingAdminService {

    private final SeatingOptionRepository seatingRepository;
    private final BlackoutDateRepository blackoutRepository;
    private final AuditService auditService;
    private final SpreadsheetParser spreadsheetParser;

    public SeatingAdminService(SeatingOptionRepository seatingRepository, BlackoutDateRepository blackoutRepository,
                               AuditService auditService, SpreadsheetParser spreadsheetParser) {
        this.seatingRepository = seatingRepository;
        this.blackoutRepository = blackoutRepository;
        this.auditService = auditService;
        this.spreadsheetParser = spreadsheetParser;
    }

    // ── Seating ──

    public List<BookingService.SeatingView> listSeating() {
        return seatingRepository.findAllByOrderBySortOrderAsc().stream().map(BookingService::toView).toList();
    }

    @Transactional
    public BookingService.SeatingView create(SeatingRequest req) {
        List<String> errors = validate(req);
        String code = normCode(req.getCode());
        if (code != null && seatingRepository.existsByCode(code)) {
            errors.add("A seating option with code " + code + " already exists.");
        }
        fail(errors);
        Instant now = Instant.now();
        SeatingOption s = SeatingOption.builder().code(code).createdAt(now).build();
        apply(s, req);
        s.setUpdatedAt(now);
        SeatingOption saved = seatingRepository.save(s);
        auditService.record("SEATING_OPTION_CREATED", "SUCCESS", "SEATING_OPTION", String.valueOf(saved.getId()),
                "code=" + saved.getCode());
        return BookingService.toView(saved);
    }

    @Transactional
    public BookingService.SeatingView update(Long id, SeatingRequest req) {
        SeatingOption s = seatingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seating option not found"));
        List<String> errors = validate(req);
        String code = normCode(req.getCode());
        if (code != null && !code.equals(s.getCode())) {
            errors.add("The code of an existing seating option can't be changed (bookings refer to it).");
        }
        fail(errors);
        apply(s, req);
        s.setUpdatedAt(Instant.now());
        SeatingOption saved = seatingRepository.save(s);
        auditService.record("SEATING_OPTION_UPDATED", "SUCCESS", "SEATING_OPTION", String.valueOf(id),
                "code=" + saved.getCode() + " capacity=" + saved.getCapacityPerSlot() + " active=" + saved.isActive());
        return BookingService.toView(saved);
    }

    @Transactional
    public void delete(Long id) {
        SeatingOption s = seatingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seating option not found"));
        seatingRepository.delete(s);
        auditService.record("SEATING_OPTION_DELETED", "SUCCESS", "SEATING_OPTION", String.valueOf(id),
                "code=" + s.getCode());
    }

    /** Columns: code,name,description,minParty,maxParty,capacityPerSlot,workFriendly,maxDurationMinutes,active,sortOrder. Upserts by code. */
    @Transactional
    public BulkUploadResult bulkImportSeating(MultipartFile file) {
        BulkUploadResult result = BulkUploadResult.builder().build();
        int row = 1;
        for (Map<String, String> r : spreadsheetParser.parse(file)) {
            row++;
            SeatingRequest req = new SeatingRequest();
            req.setCode(r.get("code"));
            req.setName(r.get("name"));
            req.setDescription(r.get("description"));
            req.setMinParty(SiteValidation.parseInt(r.get("minparty")));
            req.setMaxParty(SiteValidation.parseInt(r.get("maxparty")));
            req.setCapacityPerSlot(SiteValidation.parseInt(r.get("capacityperslot")));
            req.setWorkFriendly(SiteValidation.parseBool(r.get("workfriendly"), false));
            req.setMaxDurationMinutes(SiteValidation.parseInt(r.get("maxdurationminutes")));
            req.setActive(SiteValidation.parseBool(r.get("active"), true));
            req.setSortOrder(SiteValidation.parseInt(r.get("sortorder")));
            List<String> errors = validate(req);
            if (!errors.isEmpty()) {
                result.addError(row, String.join(" ", errors));
                continue;
            }
            String code = normCode(req.getCode());
            Instant now = Instant.now();
            SeatingOption s = seatingRepository.findByCode(code)
                    .orElse(SeatingOption.builder().code(code).createdAt(now).build());
            apply(s, req);
            s.setUpdatedAt(now);
            seatingRepository.save(s);
            result.setCreated(result.getCreated() + 1);
        }
        auditService.record("SEATING_OPTION_IMPORTED", "SUCCESS", "SEATING_OPTION", null,
                "created=" + result.getCreated() + " failed=" + result.getFailed());
        return result;
    }

    private List<String> validate(SeatingRequest req) {
        List<String> e = new ArrayList<>();
        if (req == null) {
            e.add("Request body is required.");
            return e;
        }
        String code = normCode(req.getCode());
        if (code == null || !code.matches("^[A-Z0-9_]{2,40}$")) {
            e.add("Code must be 2–40 letters, digits or underscores.");
        }
        String name = SiteValidation.trimToNull(req.getName());
        if (name == null || name.length() < 2 || name.length() > 120) {
            e.add("Name must be 2–120 characters.");
        }
        if (req.getDescription() != null && req.getDescription().length() > 500) {
            e.add("Description can be at most 500 characters.");
        }
        Integer min = req.getMinParty();
        Integer max = req.getMaxParty();
        if (min == null || min < 1 || min > 8) {
            e.add("Min party must be 1–8.");
        }
        if (max == null || max < 1 || max > 8) {
            e.add("Max party must be 1–8.");
        }
        if (min != null && max != null && min > max) {
            e.add("Min party can't be more than max party.");
        }
        if (req.getCapacityPerSlot() == null || req.getCapacityPerSlot() < 0 || req.getCapacityPerSlot() > 100) {
            e.add("Capacity per slot must be 0–100.");
        }
        if (req.getMaxDurationMinutes() == null || !BookingService.DURATIONS.contains(req.getMaxDurationMinutes())) {
            e.add("Max duration must be 60, 120, 180 or 240 minutes.");
        }
        if (req.getSortOrder() != null && (req.getSortOrder() < 0 || req.getSortOrder() > 9999)) {
            e.add("Sort order must be 0–9999.");
        }
        return e;
    }

    private static void apply(SeatingOption s, SeatingRequest req) {
        s.setName(req.getName().trim());
        s.setDescription(SiteValidation.trimToNull(req.getDescription()));
        s.setMinParty(req.getMinParty());
        s.setMaxParty(req.getMaxParty());
        s.setCapacityPerSlot(req.getCapacityPerSlot());
        s.setWorkFriendly(Boolean.TRUE.equals(req.getWorkFriendly()));
        s.setMaxDurationMinutes(req.getMaxDurationMinutes());
        s.setActive(req.getActive() == null || req.getActive());
        s.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        s.setImageUrl(SiteValidation.trimToNull(req.getImageUrl()));
        if (s.getWorkflowCode() == null) {
            s.setWorkflowCode(SiteConstants.WF_TABLE_BOOKING);
        }
        if (s.getPrice() == null) {
            s.setPrice(java.math.BigDecimal.ZERO);
        }
    }

    private static String normCode(String code) {
        String c = SiteValidation.trimToNull(code);
        return c == null ? null : c.toUpperCase(Locale.ROOT);
    }

    private static void fail(List<String> errors) {
        if (!errors.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join(" ", errors));
        }
    }

    // ── Blackouts ──

    public List<BlackoutDate> listBlackouts() {
        return blackoutRepository.findAllByOrderByBlackoutDateAsc();
    }

    @Transactional
    public BlackoutDate createBlackout(BlackoutRequest req) {
        LocalDate date = req == null ? null : SiteValidation.parseDate(req.getDate());
        if (date == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date must be YYYY-MM-DD.");
        }
        if (date.isBefore(LocalDate.now(com.webappfoundation.site.common.BusinessHoursService.ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Blackout dates can't be in the past.");
        }
        String reason = SiteValidation.trimToNull(req.getReason());
        if (reason != null && reason.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reason can be at most 200 characters.");
        }
        if (blackoutRepository.existsByBlackoutDate(date)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That date is already blocked.");
        }
        BlackoutDate saved = blackoutRepository.save(BlackoutDate.builder()
                .blackoutDate(date).reason(reason).createdAt(Instant.now()).build());
        auditService.record("BLACKOUT_DATE_CREATED", "SUCCESS", "BLACKOUT_DATE", String.valueOf(saved.getId()),
                "date=" + date);
        return saved;
    }

    @Transactional
    public void deleteBlackout(Long id) {
        BlackoutDate b = blackoutRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Blackout date not found"));
        blackoutRepository.delete(b);
        auditService.record("BLACKOUT_DATE_DELETED", "SUCCESS", "BLACKOUT_DATE", String.valueOf(id),
                "date=" + b.getBlackoutDate());
    }

    /** Columns: date (YYYY-MM-DD), reason. Existing dates are skipped. */
    @Transactional
    public BulkUploadResult bulkImportBlackouts(MultipartFile file) {
        BulkUploadResult result = BulkUploadResult.builder().build();
        int row = 1;
        for (Map<String, String> r : spreadsheetParser.parse(file)) {
            row++;
            LocalDate date = SiteValidation.parseDate(r.get("date"));
            if (date == null) {
                result.addError(row, "date must be YYYY-MM-DD");
                continue;
            }
            String reason = SiteValidation.trimToNull(r.get("reason"));
            if (reason != null && reason.length() > 200) {
                result.addError(row, "reason longer than 200 characters");
                continue;
            }
            if (blackoutRepository.existsByBlackoutDate(date)) {
                result.setSkipped(result.getSkipped() + 1);
                continue;
            }
            blackoutRepository.save(BlackoutDate.builder().blackoutDate(date).reason(reason)
                    .createdAt(Instant.now()).build());
            result.setCreated(result.getCreated() + 1);
        }
        auditService.record("BLACKOUT_DATE_IMPORTED", "SUCCESS", "BLACKOUT_DATE", null,
                "created=" + result.getCreated() + " skipped=" + result.getSkipped() + " failed=" + result.getFailed());
        return result;
    }

    @Data
    public static class SeatingRequest {
        private String code;
        private String name;
        private String description;
        private Integer minParty;
        private Integer maxParty;
        private Integer capacityPerSlot;
        private Boolean workFriendly;
        private Integer maxDurationMinutes;
        private Boolean active;
        private Integer sortOrder;
        private String imageUrl;
    }

    @Data
    public static class BlackoutRequest {
        private String date;
        private String reason;
    }
}
