package com.webappfoundation.site.suggestion;

import com.webappfoundation.dto.BulkUploadResult;
import com.webappfoundation.model.LoyaltyEventType;
import com.webappfoundation.service.AuditService;
import com.webappfoundation.service.CoinService;
import com.webappfoundation.service.LoyaltyEventService;
import com.webappfoundation.service.SpreadsheetParser;
import com.webappfoundation.site.common.SiteValidation;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * "Suggest an idea": customers submit; admins triage (New / Planned / Done) and choose which acted-on ideas show
 * publicly. Each submission records LoyaltyEventType.SUGGESTION (coins per the live rule, capped by the engine).
 * Deliberately not @Transactional around the loyalty call so a loyalty hiccup can never roll back the idea.
 */
@Service
public class SuggestionService {

    private static final int MAX_PER_DAY = 5;

    private final SuggestionRepository repository;
    private final LoyaltyEventService loyaltyEventService;
    private final CoinService coinService;
    private final AuditService auditService;
    private final SpreadsheetParser spreadsheetParser;

    public SuggestionService(SuggestionRepository repository, LoyaltyEventService loyaltyEventService,
                             CoinService coinService, AuditService auditService, SpreadsheetParser spreadsheetParser) {
        this.repository = repository;
        this.loyaltyEventService = loyaltyEventService;
        this.coinService = coinService;
        this.auditService = auditService;
        this.spreadsheetParser = spreadsheetParser;
    }

    public SubmitResult submit(Integer userId, SuggestionRequest req) {
        SiteValidation.requireUser(userId);
        String text = req == null ? null : SiteValidation.trimToNull(req.getText());
        if (text == null || text.length() < 5 || text.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your idea should be 5–500 characters.");
        }
        SuggestionCategory category = parseCategory(req.getCategory());
        if (category == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a category: Menu, Space, Hours or Other.");
        }
        if (repository.countByUserIdAndCreatedAtAfter(userId, Instant.now().minus(1, ChronoUnit.DAYS)) >= MAX_PER_DAY) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Thanks for all the ideas! You can send up to " + MAX_PER_DAY + " a day.");
        }
        Instant now = Instant.now();
        Suggestion saved = repository.save(Suggestion.builder()
                .userId(userId).text(text).category(category).status(SuggestionStatus.NEW)
                .showPublic(false).createdAt(now).updatedAt(now).build());
        BigDecimal before = coinService.spendable(userId);
        loyaltyEventService.record(userId, LoyaltyEventType.SUGGESTION, null,
                Map.of("suggestionId", saved.getId(), "category", category.name()));
        BigDecimal after = coinService.spendable(userId);
        BigDecimal awarded = after.subtract(before).max(BigDecimal.ZERO);
        return new SubmitResult(toView(saved), awarded);
    }

    public List<SuggestionView> mine(Integer userId) {
        SiteValidation.requireUser(userId);
        return repository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(SuggestionService::toView).toList();
    }

    public List<PublicIdea> actedOn() {
        return repository.findByShowPublicTrueAndStatusInOrderByUpdatedAtDesc(
                        List.of(SuggestionStatus.PLANNED, SuggestionStatus.DONE)).stream()
                .map(s -> new PublicIdea(s.getId(), s.getText(), s.getCategory().name(), s.getStatus().name(),
                        s.getPublicNote(), s.getUpdatedAt()))
                .toList();
    }

    public boolean hasSuggested(Integer userId) {
        return userId != null && repository.existsByUserId(userId);
    }

    // ── Admin ──

    public List<SuggestionView> all() {
        return repository.findAllByOrderByCreatedAtDesc().stream().map(SuggestionService::toView).toList();
    }

    public SuggestionView update(Long id, AdminUpdateRequest req) {
        Suggestion s = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Suggestion not found"));
        if (req == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }
        if (req.getStatus() != null) {
            SuggestionStatus st = parseStatus(req.getStatus());
            if (st == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be NEW, PLANNED or DONE");
            }
            s.setStatus(st);
        }
        if (req.getPublicNote() != null) {
            String note = SiteValidation.trimToNull(req.getPublicNote());
            if (note != null && note.length() > 500) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Public note can be at most 500 characters");
            }
            s.setPublicNote(note);
        }
        if (req.getShowPublic() != null) {
            s.setShowPublic(req.getShowPublic());
        }
        if (req.getCategory() != null) {
            SuggestionCategory c = parseCategory(req.getCategory());
            if (c == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category must be MENU, SPACE, HOURS or OTHER");
            }
            s.setCategory(c);
        }
        s.setUpdatedAt(Instant.now());
        Suggestion saved = repository.save(s);
        auditService.record("SUGGESTION_UPDATED", "SUCCESS", "SUGGESTION", String.valueOf(id),
                "status=" + saved.getStatus() + " public=" + saved.isShowPublic());
        return toView(saved);
    }

    public void delete(Long id) {
        Suggestion s = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Suggestion not found"));
        repository.delete(s);
        auditService.record("SUGGESTION_DELETED", "SUCCESS", "SUGGESTION", String.valueOf(id), null);
    }

    /** Columns: text, category, status, publicNote, showPublic. Imported rows have no user (no coins). */
    public BulkUploadResult bulkImport(MultipartFile file) {
        BulkUploadResult result = BulkUploadResult.builder().build();
        int row = 1;
        for (Map<String, String> r : spreadsheetParser.parse(file)) {
            row++;
            String text = SiteValidation.trimToNull(r.get("text"));
            if (text == null || text.length() < 5 || text.length() > 500) {
                result.addError(row, "text must be 5–500 characters");
                continue;
            }
            SuggestionCategory c = r.get("category") == null || r.get("category").isBlank()
                    ? SuggestionCategory.OTHER : parseCategory(r.get("category"));
            SuggestionStatus st = r.get("status") == null || r.get("status").isBlank()
                    ? SuggestionStatus.NEW : parseStatus(r.get("status"));
            if (c == null || st == null) {
                result.addError(row, "invalid category or status");
                continue;
            }
            String note = SiteValidation.trimToNull(r.get("publicnote"));
            if (note != null && note.length() > 500) {
                result.addError(row, "publicNote longer than 500 characters");
                continue;
            }
            Instant now = Instant.now();
            repository.save(Suggestion.builder().text(text).category(c).status(st).publicNote(note)
                    .showPublic(SiteValidation.parseBool(r.get("showpublic"), false))
                    .createdAt(now).updatedAt(now).build());
            result.setCreated(result.getCreated() + 1);
        }
        auditService.record("SUGGESTION_IMPORTED", "SUCCESS", "SUGGESTION", null,
                "created=" + result.getCreated() + " failed=" + result.getFailed());
        return result;
    }

    private static SuggestionCategory parseCategory(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return SuggestionCategory.valueOf(v.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static SuggestionStatus parseStatus(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return SuggestionStatus.valueOf(v.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static SuggestionView toView(Suggestion s) {
        return new SuggestionView(s.getId(), s.getUserId(), s.getText(), s.getCategory().name(), s.getStatus().name(),
                s.getPublicNote(), s.isShowPublic(), s.getCreatedAt(), s.getUpdatedAt());
    }

    @Data
    public static class SuggestionRequest {
        private String text;
        private String category;
    }

    @Data
    public static class AdminUpdateRequest {
        private String status;
        private String publicNote;
        private Boolean showPublic;
        private String category;
    }

    public record SuggestionView(Long id, Integer userId, String text, String category, String status,
                                 String publicNote, boolean showPublic, Instant createdAt, Instant updatedAt) {
    }

    public record PublicIdea(Long id, String text, String category, String status, String publicNote,
                             Instant updatedAt) {
    }

    public record SubmitResult(SuggestionView suggestion, BigDecimal coinsAwarded) {
    }
}
