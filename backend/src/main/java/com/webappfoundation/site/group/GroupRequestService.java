package com.webappfoundation.site.group;

import com.webappfoundation.connector.OrderItemSnapshot;
import com.webappfoundation.dto.BulkUploadResult;
import com.webappfoundation.model.Order;
import com.webappfoundation.service.AuditService;
import com.webappfoundation.service.SpreadsheetParser;
import com.webappfoundation.site.common.BusinessHoursService;
import com.webappfoundation.site.common.DetailsStatus;
import com.webappfoundation.site.common.OrderDetailsLinker;
import com.webappfoundation.site.common.SiteConstants;
import com.webappfoundation.site.common.SiteValidation;
import com.webappfoundation.site.common.SiteValidationResult;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Team orders & gatherings (GROUP_REQUEST): ₹0 request through the order spine, details validated before
 * checkout, quote (note + amount) added by the manager. Payment for quotes is offline in phase 1.
 */
@Service
public class GroupRequestService {

    private static final BigDecimal MAX_QUOTE = new BigDecimal("1000000");
    private static final BigDecimal MAX_BUDGET = new BigDecimal("5000");

    private final GroupPackageRepository packageRepository;
    private final GroupRequestDetailsRepository detailsRepository;
    private final BusinessHoursService hours;
    private final OrderDetailsLinker linker;
    private final AuditService auditService;
    private final SpreadsheetParser spreadsheetParser;

    public GroupRequestService(GroupPackageRepository packageRepository, GroupRequestDetailsRepository detailsRepository,
                               BusinessHoursService hours, OrderDetailsLinker linker, AuditService auditService,
                               SpreadsheetParser spreadsheetParser) {
        this.packageRepository = packageRepository;
        this.detailsRepository = detailsRepository;
        this.hours = hours;
        this.linker = linker;
        this.auditService = auditService;
        this.spreadsheetParser = spreadsheetParser;
    }

    // ── Packages ──

    public List<PackageView> publicPackages() {
        return packageRepository.findByActiveTrueOrderBySortOrderAsc().stream().map(GroupRequestService::toView).toList();
    }

    public List<PackageView> adminPackages() {
        return packageRepository.findAllByOrderBySortOrderAsc().stream().map(GroupRequestService::toView).toList();
    }

    static PackageView toView(GroupPackage g) {
        return new PackageView(g.getId(), SiteConstants.ITEM_GROUP_PACKAGE, g.getCode(), g.getName(), g.getDescription(),
                g.getMinHeadcount(), g.getMaxHeadcount(), g.isActive(), g.getSortOrder(), g.getImageUrl(),
                g.getWorkflowCode() == null ? SiteConstants.WF_GROUP_REQUEST : g.getWorkflowCode());
    }

    @Transactional
    public PackageView createPackage(PackageRequest req) {
        List<String> e = validatePackage(req);
        String code = normCode(req == null ? null : req.getCode());
        if (code != null && packageRepository.existsByCode(code)) {
            e.add("A package with code " + code + " already exists.");
        }
        fail(e);
        Instant now = Instant.now();
        GroupPackage g = GroupPackage.builder().code(code).createdAt(now).build();
        applyPackage(g, req);
        GroupPackage saved = packageRepository.save(g);
        auditService.record("GROUP_PACKAGE_CREATED", "SUCCESS", "GROUP_PACKAGE", String.valueOf(saved.getId()),
                "code=" + saved.getCode());
        return toView(saved);
    }

    @Transactional
    public PackageView updatePackage(Long id, PackageRequest req) {
        GroupPackage g = packageRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Package not found"));
        List<String> e = validatePackage(req);
        String code = normCode(req == null ? null : req.getCode());
        if (code != null && !code.equals(g.getCode())) {
            e.add("The code of an existing package can't be changed.");
        }
        fail(e);
        applyPackage(g, req);
        GroupPackage saved = packageRepository.save(g);
        auditService.record("GROUP_PACKAGE_UPDATED", "SUCCESS", "GROUP_PACKAGE", String.valueOf(id),
                "code=" + saved.getCode() + " active=" + saved.isActive());
        return toView(saved);
    }

    @Transactional
    public void deletePackage(Long id) {
        GroupPackage g = packageRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Package not found"));
        packageRepository.delete(g);
        auditService.record("GROUP_PACKAGE_DELETED", "SUCCESS", "GROUP_PACKAGE", String.valueOf(id),
                "code=" + g.getCode());
    }

    /** Columns: code,name,description,minHeadcount,maxHeadcount,active,sortOrder. Upserts by code. */
    @Transactional
    public BulkUploadResult bulkImportPackages(MultipartFile file) {
        BulkUploadResult result = BulkUploadResult.builder().build();
        int row = 1;
        for (Map<String, String> r : spreadsheetParser.parse(file)) {
            row++;
            PackageRequest req = new PackageRequest();
            req.setCode(r.get("code"));
            req.setName(r.get("name"));
            req.setDescription(r.get("description"));
            req.setMinHeadcount(SiteValidation.parseInt(r.get("minheadcount")));
            req.setMaxHeadcount(SiteValidation.parseInt(r.get("maxheadcount")));
            req.setActive(SiteValidation.parseBool(r.get("active"), true));
            req.setSortOrder(SiteValidation.parseInt(r.get("sortorder")));
            List<String> e = validatePackage(req);
            if (!e.isEmpty()) {
                result.addError(row, String.join(" ", e));
                continue;
            }
            String code = normCode(req.getCode());
            GroupPackage g = packageRepository.findByCode(code)
                    .orElse(GroupPackage.builder().code(code).createdAt(Instant.now()).build());
            applyPackage(g, req);
            packageRepository.save(g);
            result.setCreated(result.getCreated() + 1);
        }
        auditService.record("GROUP_PACKAGE_IMPORTED", "SUCCESS", "GROUP_PACKAGE", null,
                "created=" + result.getCreated() + " failed=" + result.getFailed());
        return result;
    }

    private static List<String> validatePackage(PackageRequest req) {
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
        if (req.getDescription() != null && req.getDescription().length() > 1000) {
            e.add("Description can be at most 1000 characters.");
        }
        Integer min = req.getMinHeadcount();
        Integer max = req.getMaxHeadcount();
        if (min == null || min < 1 || min > 60) {
            e.add("Min headcount must be 1–60.");
        }
        if (max == null || max < 1 || max > 60) {
            e.add("Max headcount must be 1–60.");
        }
        if (min != null && max != null && min > max) {
            e.add("Min headcount can't be more than max headcount.");
        }
        if (req.getSortOrder() != null && (req.getSortOrder() < 0 || req.getSortOrder() > 9999)) {
            e.add("Sort order must be 0–9999.");
        }
        return e;
    }

    private static void applyPackage(GroupPackage g, PackageRequest req) {
        g.setName(req.getName().trim());
        g.setDescription(SiteValidation.trimToNull(req.getDescription()));
        g.setMinHeadcount(req.getMinHeadcount());
        g.setMaxHeadcount(req.getMaxHeadcount());
        g.setActive(req.getActive() == null || req.getActive());
        g.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        g.setImageUrl(SiteValidation.trimToNull(req.getImageUrl()));
        if (g.getWorkflowCode() == null) {
            g.setWorkflowCode(SiteConstants.WF_GROUP_REQUEST);
        }
        g.setUpdatedAt(Instant.now());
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

    // ── Validate / prepare ──

    public SiteValidationResult validate(GroupRequest req) {
        return SiteValidationResult.of(check(req).errors);
    }

    @Transactional
    public PreparedGroup prepare(Integer userId, GroupRequest req) {
        SiteValidation.requireUser(userId);
        Checked c = check(req);
        if (!c.errors.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join(" ", c.errors));
        }
        Instant now = Instant.now();
        GroupRequestDetails d = detailsRepository.save(GroupRequestDetails.builder()
                .token(SiteConstants.TOKEN_GROUP + UUID.randomUUID())
                .userId(userId)
                .status(DetailsStatus.DRAFT)
                .packageCode(c.pkg.getCode())
                .packageName(c.pkg.getName())
                .eventDate(c.date)
                .eventTime(c.time)
                .headcount(c.headcount)
                .fulfilment(c.fulfilment)
                .address(c.address)
                .dietaryNotes(c.dietaryNotes)
                .budgetPerHead(c.budgetPerHead)
                .organisation(c.organisation)
                .contactName(c.name)
                .phone(c.phone)
                .createdAt(now)
                .updatedAt(now)
                .build());
        return new PreparedGroup(d.getToken(), summary(d), SiteConstants.ITEM_GROUP_PACKAGE, c.pkg.getId(),
                SiteConstants.WF_GROUP_REQUEST);
    }

    @Transactional
    public String consumeForCheckout(String token, Integer userId, List<OrderItemSnapshot> items) {
        GroupRequestDetails d = detailsRepository.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Your request details have expired — please fill in the request form again."));
        if (userId == null || !userId.equals(d.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "These request details belong to another account");
        }
        if (d.getStatus() == DetailsStatus.PLACED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This request has already been sent.");
        }
        if (items == null || items.size() != 1 || !SiteConstants.ITEM_GROUP_PACKAGE.equals(items.get(0).getItemType())
                || items.get(0).getQuantity() != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A group request checks out on its own: exactly one request type, quantity 1.");
        }
        GroupPackage pkg = packageRepository.findById(items.get(0).getItemId()).orElse(null);
        if (pkg == null || !pkg.getCode().equals(d.getPackageCode())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The request type in your cart doesn't match your details.");
        }
        Checked c = check(toRequest(d));
        if (!c.errors.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.join(" ", c.errors));
        }
        d.setStatus(DetailsStatus.PLACED);
        d.setUpdatedAt(Instant.now());
        detailsRepository.save(d);
        return "Group request: " + summary(d);
    }

    // ── Linking / reads ──

    @Transactional
    public Optional<GroupRequestDetails> forOrder(Order order) {
        if (order == null || order.getId() == null) {
            return Optional.empty();
        }
        Optional<GroupRequestDetails> byId = detailsRepository.findFirstByOrderId(order.getId());
        if (byId.isPresent()) {
            return byId;
        }
        String token = OrderDetailsLinker.tokenOf(order, SiteConstants.TOKEN_GROUP);
        if (token == null) {
            return Optional.empty();
        }
        return detailsRepository.findByToken(token).map(d -> {
            d.setOrderId(order.getId());
            return detailsRepository.save(d);
        });
    }

    public List<AdminGroupView> adminList() {
        List<AdminGroupView> out = new ArrayList<>();
        for (GroupRequestDetails d : detailsRepository.findByStatusOrderByCreatedAtDesc(DetailsStatus.PLACED)) {
            Order o = d.getOrderId() != null ? linker.order(d.getOrderId()).orElse(null)
                    : linker.orderForToken(d.getToken()).orElse(null);
            if (o != null && d.getOrderId() == null) {
                d.setOrderId(o.getId());
                detailsRepository.save(d);
            }
            out.add(new AdminGroupView(o == null ? null : o.getId(), o == null ? null : o.getOrderNumber(),
                    o == null ? null : o.getCurrentStageCode(), view(d)));
        }
        return out;
    }

    /** Set the manager's quote on a group request (by order id). Returns the updated view. */
    @Transactional
    public GroupView updateQuote(Long orderId, String quoteNote, BigDecimal quoteAmount) {
        Order order = linker.order(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!SiteConstants.WF_GROUP_REQUEST.equals(order.getWorkflowCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That order is not a group request");
        }
        GroupRequestDetails d = forOrder(order)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No request details for this order"));
        List<String> e = new ArrayList<>();
        String note = SiteValidation.trimToNull(quoteNote);
        if (note == null || note.length() < 5 || note.length() > 1000) {
            e.add("Quote note must be 5–1000 characters.");
        }
        if (quoteAmount == null || quoteAmount.signum() < 0 || quoteAmount.compareTo(MAX_QUOTE) > 0) {
            e.add("Quote amount must be between ₹0 and ₹10,00,000.");
        }
        fail(e);
        d.setQuoteNote(note);
        d.setQuoteAmount(quoteAmount);
        d.setQuotedAt(Instant.now());
        d.setUpdatedAt(Instant.now());
        detailsRepository.save(d);
        auditService.record("GROUP_QUOTE_UPDATED", "SUCCESS", "ORDER", String.valueOf(orderId),
                "amount=" + quoteAmount);
        return view(d);
    }

    /** Columns: orderId, quoteNote, quoteAmount. Sets quotes only (stage moves stay on the board). */
    public BulkUploadResult bulkImportQuotes(MultipartFile file) {
        BulkUploadResult result = BulkUploadResult.builder().build();
        int row = 1;
        for (Map<String, String> r : spreadsheetParser.parse(file)) {
            row++;
            Long orderId = SiteValidation.parseLong(r.get("orderid"));
            if (orderId == null) {
                result.addError(row, "orderId is required");
                continue;
            }
            try {
                updateQuote(orderId, r.get("quotenote"), SiteValidation.parseDecimal(r.get("quoteamount")));
                result.setCreated(result.getCreated() + 1);
            } catch (ResponseStatusException ex) {
                result.addError(row, ex.getReason() == null ? "invalid row" : ex.getReason());
            }
        }
        auditService.record("GROUP_QUOTE_IMPORTED", "SUCCESS", "ORDER", null,
                "updated=" + result.getCreated() + " failed=" + result.getFailed());
        return result;
    }

    public GroupView view(GroupRequestDetails d) {
        return new GroupView(d.getOrderId(), d.getPackageCode(), d.getPackageName(), d.getEventDate().toString(),
                SiteValidation.hhmm(d.getEventTime()), d.getHeadcount(), d.getFulfilment().name(), d.getAddress(),
                d.getDietaryNotes(), d.getBudgetPerHead(), d.getOrganisation(), d.getContactName(), d.getPhone(),
                d.getQuoteNote(), d.getQuoteAmount(), d.getQuotedAt(), summary(d));
    }

    public String summary(GroupRequestDetails d) {
        LocalDateTime at = hours.toLocal(d.getEventDate(), d.getEventTime());
        String how = switch (d.getFulfilment()) {
            case PICKUP -> "pickup";
            case DELIVERY -> "delivery";
            case IN_CAFE -> "in the cafe";
        };
        return (d.getPackageName() == null ? d.getPackageCode() : d.getPackageName()) + " · " + d.getHeadcount()
                + " people · " + SiteValidation.humanDate(at.toLocalDate()) + ", " + SiteValidation.humanTime(at)
                + " · " + how;
    }

    // ── Core check ──

    private Checked check(GroupRequest r) {
        Checked c = new Checked();
        List<String> e = c.errors;
        if (r == null) {
            e.add("Request details are required.");
            return c;
        }
        String code = normCode(r.getPackageCode());
        c.pkg = code == null ? null : packageRepository.findByCode(code).filter(GroupPackage::isActive).orElse(null);
        if (c.pkg == null) {
            e.add("Choose what you're planning.");
        }
        c.date = SiteValidation.parseDate(r.getDate());
        LocalDate today = hours.today();
        if (c.date == null) {
            e.add("Pick a date.");
        } else if (c.date.isBefore(today.plusDays(1)) || c.date.isAfter(today.plusDays(120))) {
            e.add("Group requests need at least a day's notice (and up to 120 days ahead).");
        }
        c.time = SiteValidation.parseTime(r.getTime());
        if (c.time == null) {
            e.add("Pick a time.");
        } else if (c.date != null) {
            LocalDateTime at = hours.toLocal(c.date, c.time);
            if (at.isBefore(hours.opensAt(c.date)) || at.isAfter(hours.lastSeatingAt(c.date))) {
                e.add("Pick a time between " + SiteValidation.humanTime(hours.opensAt(c.date)) + " and 12:30 AM.");
            }
        }
        Integer hc = r.getHeadcount();
        if (hc == null || hc < 6 || hc > 60) {
            e.add("Headcount must be between 6 and 60.");
        } else {
            c.headcount = hc;
            if (c.pkg != null && (hc < c.pkg.getMinHeadcount() || hc > c.pkg.getMaxHeadcount())) {
                e.add(c.pkg.getName() + " suits " + c.pkg.getMinHeadcount() + "–" + c.pkg.getMaxHeadcount() + " people.");
            }
        }
        String f = SiteValidation.trimToNull(r.getFulfilment());
        try {
            c.fulfilment = f == null ? null : GroupFulfilment.valueOf(f.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            c.fulfilment = null;
        }
        if (c.fulfilment == null) {
            e.add("Choose pickup, delivery or in the cafe.");
        }
        c.address = SiteValidation.trimToNull(r.getAddress());
        if (c.fulfilment == GroupFulfilment.DELIVERY && (c.address == null || c.address.length() < 10)) {
            e.add("Enter the delivery address (we deliver within about 3 km of Baner).");
        }
        if (c.address != null && c.address.length() > 300) {
            e.add("Address can be at most 300 characters.");
        }
        c.dietaryNotes = SiteValidation.checkOptionalText(r.getDietaryNotes(), 300, "Dietary notes", e);
        c.organisation = SiteValidation.checkOptionalText(r.getOrganisation(), 100, "Organisation", e);
        BigDecimal budget = r.getBudgetPerHead();
        if (budget != null && (budget.signum() <= 0 || budget.compareTo(MAX_BUDGET) > 0)) {
            e.add("Budget per head must be between ₹1 and ₹5,000 (or leave it blank).");
        }
        c.budgetPerHead = budget;
        c.name = SiteValidation.checkName(r.getName(), e);
        c.phone = SiteValidation.checkPhone(r.getPhone(), e);
        return c;
    }

    private static GroupRequest toRequest(GroupRequestDetails d) {
        GroupRequest r = new GroupRequest();
        r.setPackageCode(d.getPackageCode());
        r.setDate(d.getEventDate().toString());
        r.setTime(SiteValidation.hhmm(d.getEventTime()));
        r.setHeadcount(d.getHeadcount());
        r.setFulfilment(d.getFulfilment().name());
        r.setAddress(d.getAddress());
        r.setDietaryNotes(d.getDietaryNotes());
        r.setBudgetPerHead(d.getBudgetPerHead());
        r.setOrganisation(d.getOrganisation());
        r.setName(d.getContactName());
        r.setPhone(d.getPhone());
        return r;
    }

    private static final class Checked {
        private final List<String> errors = new ArrayList<>();
        private GroupPackage pkg;
        private LocalDate date;
        private LocalTime time;
        private int headcount;
        private GroupFulfilment fulfilment;
        private String address;
        private String dietaryNotes;
        private BigDecimal budgetPerHead;
        private String organisation;
        private String name;
        private String phone;
    }

    // ── DTOs ──

    @Data
    public static class GroupRequest {
        private String packageCode;
        private String date;
        private String time;
        private Integer headcount;
        private String fulfilment;
        private String address;
        private String dietaryNotes;
        private BigDecimal budgetPerHead;
        private String organisation;
        private String name;
        private String phone;
    }

    @Data
    public static class PackageRequest {
        private String code;
        private String name;
        private String description;
        private Integer minHeadcount;
        private Integer maxHeadcount;
        private Boolean active;
        private Integer sortOrder;
        private String imageUrl;
    }

    @Data
    public static class QuoteRequest {
        private String quoteNote;
        private BigDecimal quoteAmount;
        /** When true and the request is still RECEIVED, the order moves to QUOTED (emails the quote). */
        private Boolean moveToQuoted;
    }

    public record PackageView(Long id, String itemType, String code, String name, String description, int minHeadcount,
                              int maxHeadcount, boolean active, int sortOrder, String imageUrl, String workflowCode) {
    }

    public record PreparedGroup(String token, String summary, String itemType, Long itemId, String workflowCode) {
    }

    public record GroupView(Long orderId, String packageCode, String packageName, String date, String time,
                            int headcount, String fulfilment, String address, String dietaryNotes,
                            BigDecimal budgetPerHead, String organisation, String name, String phone, String quoteNote,
                            BigDecimal quoteAmount, Instant quotedAt, String summary) {
    }

    public record AdminGroupView(Long orderId, String orderNumber, String stageCode, GroupView request) {
    }
}
