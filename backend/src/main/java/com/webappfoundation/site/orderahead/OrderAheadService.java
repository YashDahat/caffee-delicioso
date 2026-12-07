package com.webappfoundation.site.orderahead;

import com.webappfoundation.connector.OrderItemSnapshot;
import com.webappfoundation.dto.BulkUploadResult;
import com.webappfoundation.model.Order;
import com.webappfoundation.model.Product;
import com.webappfoundation.repository.ProductRepository;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Order ahead (ORDER_AHEAD): the public menu (Products bound to the workflow + cafe flags), pickup/table
 * validation (open now, pickup ≤ 01:40 of the business day, table 1–30) and seasonal availability.
 */
@Service
public class OrderAheadService {

    public static final List<String> CATEGORY_ORDER = List.of(
            "Espresso bar", "Cold coffee", "Korean buns & bakes", "Desserts", "Midnight bundles");
    private static final int ASAP_MINUTES = 20;

    private final ProductRepository productRepository;
    private final MenuItemFlagsRepository flagsRepository;
    private final PickupDetailsRepository detailsRepository;
    private final BusinessHoursService hours;
    private final OrderDetailsLinker linker;
    private final AuditService auditService;
    private final SpreadsheetParser spreadsheetParser;

    public OrderAheadService(ProductRepository productRepository, MenuItemFlagsRepository flagsRepository,
                             PickupDetailsRepository detailsRepository, BusinessHoursService hours,
                             OrderDetailsLinker linker, AuditService auditService,
                             SpreadsheetParser spreadsheetParser) {
        this.productRepository = productRepository;
        this.flagsRepository = flagsRepository;
        this.detailsRepository = detailsRepository;
        this.hours = hours;
        this.linker = linker;
        this.auditService = auditService;
        this.spreadsheetParser = spreadsheetParser;
    }

    // ── Menu ──

    public MenuView menu() {
        List<Product> products = productRepository.findByActiveTrue().stream()
                .filter(p -> SiteConstants.WF_ORDER_AHEAD.equals(p.getWorkflowCode()))
                .toList();
        Map<Long, MenuItemFlags> flags = flagsFor(products.stream().map(Product::getId).toList());
        int month = hours.today().getMonthValue();
        Map<String, List<MenuItem>> byCategory = new LinkedHashMap<>();
        for (String c : CATEGORY_ORDER) {
            byCategory.put(c, new ArrayList<>());
        }
        boolean allConfirmed = true;
        for (Product p : products) {
            MenuItemFlags f = flags.get(p.getId());
            MenuItem item = toItem(p, f, month);
            allConfirmed &= item.priceConfirmed();
            String cat = p.getCategory() == null || p.getCategory().isBlank() ? "More" : p.getCategory();
            byCategory.computeIfAbsent(cat, k -> new ArrayList<>()).add(item);
        }
        List<MenuCategory> categories = new ArrayList<>();
        for (Map.Entry<String, List<MenuItem>> e : byCategory.entrySet()) {
            if (e.getValue().isEmpty()) {
                continue;
            }
            List<MenuItem> items = new ArrayList<>(e.getValue());
            items.sort(Comparator.comparingInt(MenuItem::sortOrder).thenComparing(MenuItem::name));
            categories.add(new MenuCategory(e.getKey(), items));
        }
        LocalDateTime now = hours.now();
        boolean open = hours.isOpen(now);
        LocalDate day = hours.businessDayOf(now);
        return new MenuView(open, open ? null : hours.opensAt(day).toString(), hours.lastPickupAt(day).toString(),
                allConfirmed, SiteConstants.WF_ORDER_AHEAD, categories);
    }

    private MenuItem toItem(Product p, MenuItemFlags f, int month) {
        boolean veg = f == null || f.isVeg();
        boolean signature = f != null && f.isSignature();
        Integer from = f == null ? null : f.getSeasonalFromMonth();
        Integer to = f == null ? null : f.getSeasonalToMonth();
        boolean seasonal = from != null && to != null;
        return new MenuItem(p.getId(), SiteConstants.ITEM_PRODUCT, p.getSlug(), p.getName(),
                f == null ? null : f.getNameMr(), p.getDescription(), p.getPrice(), p.getImageUrl(), p.getCategory(),
                veg, signature, seasonal, from, to, inSeason(from, to, month),
                f != null && f.isPriceConfirmed(), f == null ? 0 : f.getSortOrder());
    }

    static boolean inSeason(Integer from, Integer to, int month) {
        if (from == null || to == null) {
            return true;
        }
        return from <= to ? (month >= from && month <= to) : (month >= from || month <= to);
    }

    private Map<Long, MenuItemFlags> flagsFor(List<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return flagsRepository.findByProductIdIn(productIds).stream()
                .collect(Collectors.toMap(MenuItemFlags::getProductId, Function.identity(), (a, b) -> a));
    }

    // ── Pickup slots ──

    public SlotsView slots() {
        LocalDateTime now = hours.now();
        boolean open = hours.isOpen(now);
        LocalDate day = hours.businessDayOf(now);
        if (!open) {
            return new SlotsView(false, null, hours.opensAt(day).toString(), List.of());
        }
        LocalDateTime asap = roundUp5(now.plusMinutes(ASAP_MINUTES));
        List<String> slots = hours.pickupSlots(day, now.plusMinutes(15)).stream()
                .map(t -> SiteValidation.hhmm(t.toLocalTime())).toList();
        return new SlotsView(true, asap.isAfter(hours.lastPickupAt(day)) ? null : asap.toString(), null, slots);
    }

    // ── Validate / prepare ──

    public SiteValidationResult validate(PickupRequest req) {
        return SiteValidationResult.of(check(req, 15).errors);
    }

    @Transactional
    public PreparedPickup prepare(Integer userId, PickupRequest req) {
        SiteValidation.requireUser(userId);
        Checked c = check(req, 15);
        if (!c.errors.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join(" ", c.errors));
        }
        Instant now = Instant.now();
        PickupDetails d = detailsRepository.save(PickupDetails.builder()
                .token(SiteConstants.TOKEN_PICKUP + UUID.randomUUID())
                .userId(userId)
                .status(DetailsStatus.DRAFT)
                .mode(c.mode)
                .asap(c.asap)
                .pickupAt(c.pickupAt)
                .tableNo(c.tableNo)
                .guestName(c.name)
                .phone(c.phone)
                .note(c.note)
                .createdAt(now)
                .updatedAt(now)
                .build());
        return new PreparedPickup(d.getToken(), summary(d), d.getPickupAt() == null ? null : d.getPickupAt().toString(),
                SiteConstants.WF_ORDER_AHEAD);
    }

    /** Called by the checkout connector inside placeOrder's transaction. Returns the summary label. */
    @Transactional
    public String consumeForCheckout(String token, Integer userId, List<OrderItemSnapshot> items) {
        PickupDetails d = detailsRepository.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Your pickup details have expired — please choose pickup or table again."));
        if (userId == null || !userId.equals(d.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "These order details belong to another account");
        }
        if (d.getStatus() == DetailsStatus.PLACED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order has already been placed.");
        }
        int month = hours.today().getMonthValue();
        for (OrderItemSnapshot i : items == null ? List.<OrderItemSnapshot>of() : items) {
            if (!SiteConstants.ITEM_PRODUCT.equals(i.getItemType())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Only menu items can be ordered ahead.");
            }
            Product p = productRepository.findById(i.getItemId()).orElse(null);
            if (p == null || !SiteConstants.WF_ORDER_AHEAD.equals(p.getWorkflowCode())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "An item in your cart isn't on the order-ahead menu.");
            }
            MenuItemFlags f = flagsRepository.findByProductId(p.getId()).orElse(null);
            if (f != null && !inSeason(f.getSeasonalFromMonth(), f.getSeasonalToMonth(), month)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, p.getName() + " is out of season right now.");
            }
        }
        Checked c = check(toRequest(d), 5);
        if (!c.errors.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.join(" ", c.errors));
        }
        d.setPickupAt(c.pickupAt); // ASAP is re-timed at checkout
        d.setStatus(DetailsStatus.PLACED);
        d.setUpdatedAt(Instant.now());
        detailsRepository.save(d);
        return "Order ahead: " + summary(d);
    }

    // ── Linking / reads ──

    @Transactional
    public Optional<PickupDetails> forOrder(Order order) {
        if (order == null || order.getId() == null) {
            return Optional.empty();
        }
        Optional<PickupDetails> byId = detailsRepository.findFirstByOrderId(order.getId());
        if (byId.isPresent()) {
            return byId;
        }
        String token = OrderDetailsLinker.tokenOf(order, SiteConstants.TOKEN_PICKUP);
        if (token == null) {
            return Optional.empty();
        }
        return detailsRepository.findByToken(token).map(d -> {
            d.setOrderId(order.getId());
            return detailsRepository.save(d);
        });
    }

    public List<AdminPickupView> adminList() {
        List<AdminPickupView> out = new ArrayList<>();
        for (PickupDetails d : detailsRepository.findByStatusOrderByCreatedAtDesc(DetailsStatus.PLACED).stream()
                .limit(300).toList()) {
            Order o = d.getOrderId() != null ? linker.order(d.getOrderId()).orElse(null)
                    : linker.orderForToken(d.getToken()).orElse(null);
            if (o != null && d.getOrderId() == null) {
                d.setOrderId(o.getId());
                detailsRepository.save(d);
            }
            out.add(new AdminPickupView(o == null ? null : o.getId(), o == null ? null : o.getOrderNumber(),
                    o == null ? null : o.getCurrentStageCode(), view(d)));
        }
        return out;
    }

    public PickupView view(PickupDetails d) {
        return new PickupView(d.getOrderId(), d.getMode().name(), d.isAsap(),
                d.getPickupAt() == null ? null : d.getPickupAt().toString(), d.getTableNo(), d.getGuestName(),
                d.getPhone(), d.getNote(), summary(d));
    }

    public String summary(PickupDetails d) {
        if (d.getMode() == PickupMode.TABLE) {
            return "To table " + d.getTableNo() + " · " + d.getGuestName();
        }
        return "Pickup at the counter " + (d.isAsap() ? "ASAP (~" + SiteValidation.humanTime(d.getPickupAt()) + ")"
                : "at " + SiteValidation.humanTime(d.getPickupAt())) + " · " + d.getGuestName();
    }

    // ── Core check ──

    private Checked check(PickupRequest r, int minLeadMinutes) {
        Checked c = new Checked();
        List<String> e = c.errors;
        if (r == null) {
            e.add("Order details are required.");
            return c;
        }
        LocalDateTime now = hours.now();
        LocalDate day = hours.businessDayOf(now);
        boolean open = hours.isOpen(now);
        if (!open) {
            e.add("We're closed right now (open 8:00 AM – 2:00 AM; Sundays from 8:30 AM). Order ahead opens again at "
                    + SiteValidation.humanTime(hours.opensAt(day)) + ".");
        }
        String modeRaw = SiteValidation.trimToNull(r.getMode());
        try {
            c.mode = modeRaw == null ? null : PickupMode.valueOf(modeRaw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            c.mode = null;
        }
        if (c.mode == null) {
            e.add("Choose counter pickup or table service.");
        } else if (c.mode == PickupMode.PICKUP) {
            c.asap = Boolean.TRUE.equals(r.getAsap());
            LocalDateTime last = hours.lastPickupAt(day);
            if (c.asap) {
                c.pickupAt = roundUp5(now.plusMinutes(ASAP_MINUTES));
                if (open && c.pickupAt.isAfter(last)) {
                    e.add("It's too close to closing for an ASAP pickup (last pickup 1:40 AM).");
                }
            } else {
                LocalTime t = SiteValidation.parseTime(r.getPickupAt());
                if (t == null) {
                    e.add("Choose a pickup time (or ASAP).");
                } else {
                    c.pickupAt = hours.toLocal(day, t);
                    if (open && c.pickupAt.isBefore(now.plusMinutes(minLeadMinutes))) {
                        e.add("Pickup time must be at least " + minLeadMinutes + " minutes from now.");
                    } else if (open && c.pickupAt.isAfter(last)) {
                        e.add("The last pickup is at 1:40 AM.");
                    }
                }
            }
        } else {
            Integer table = r.getTableNo();
            if (table == null || table < 1 || table > 30) {
                e.add("Enter your table number (1–30).");
            } else {
                c.tableNo = table;
            }
        }
        c.name = SiteValidation.checkName(r.getName(), e);
        c.phone = SiteValidation.checkPhone(r.getPhone(), e);
        c.note = SiteValidation.checkOptionalText(r.getNote(), 140, "Note", e);
        return c;
    }

    private static LocalDateTime roundUp5(LocalDateTime t) {
        LocalDateTime base = t.withSecond(0).withNano(0);
        int rem = base.getMinute() % 5;
        return rem == 0 && t.getSecond() == 0 && t.getNano() == 0 ? base : base.plusMinutes(5 - rem);
    }

    private static PickupRequest toRequest(PickupDetails d) {
        PickupRequest r = new PickupRequest();
        r.setMode(d.getMode().name());
        r.setAsap(d.isAsap());
        r.setPickupAt(d.getPickupAt() == null ? null : SiteValidation.hhmm(d.getPickupAt().toLocalTime()));
        r.setTableNo(d.getTableNo());
        r.setName(d.getGuestName());
        r.setPhone(d.getPhone());
        r.setNote(d.getNote());
        return r;
    }

    private static final class Checked {
        private final List<String> errors = new ArrayList<>();
        private PickupMode mode;
        private boolean asap;
        private LocalDateTime pickupAt;
        private Integer tableNo;
        private String name;
        private String phone;
        private String note;
    }

    // ── Admin menu flags ──

    public List<FlagsView> listFlags() {
        List<Product> products = productRepository.findAll().stream()
                .filter(p -> SiteConstants.WF_ORDER_AHEAD.equals(p.getWorkflowCode()))
                .sorted(Comparator.comparing(Product::getName))
                .toList();
        Map<Long, MenuItemFlags> flags = flagsFor(products.stream().map(Product::getId).toList());
        return products.stream().map(p -> toFlagsView(p, flags.get(p.getId()))).toList();
    }

    @Transactional
    public FlagsView updateFlags(Long productId, FlagsRequest req) {
        Product p = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        List<String> errors = validateFlags(req);
        if (!errors.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join(" ", errors));
        }
        MenuItemFlags f = flagsRepository.findByProductId(productId)
                .orElse(MenuItemFlags.builder().productId(productId).build());
        applyFlags(f, req);
        MenuItemFlags saved = flagsRepository.save(f);
        auditService.record("MENU_FLAGS_UPDATED", "SUCCESS", "PRODUCT", String.valueOf(productId),
                "veg=" + saved.isVeg() + " signature=" + saved.isSignature() + " priceConfirmed=" + saved.isPriceConfirmed());
        return toFlagsView(p, saved);
    }

    /** Columns: productId or slug, nameMr, veg, signature, seasonalFromMonth, seasonalToMonth, priceConfirmed, sortOrder. */
    @Transactional
    public BulkUploadResult bulkImportFlags(MultipartFile file) {
        BulkUploadResult result = BulkUploadResult.builder().build();
        int row = 1;
        for (Map<String, String> r : spreadsheetParser.parse(file)) {
            row++;
            Long pid = SiteValidation.parseLong(r.get("productid"));
            Product p = pid != null ? productRepository.findById(pid).orElse(null)
                    : productRepository.findBySlug(r.getOrDefault("slug", "").trim()).orElse(null);
            if (p == null) {
                result.addError(row, "product not found (give productId or slug)");
                continue;
            }
            FlagsRequest req = new FlagsRequest();
            req.setNameMr(r.get("namemr"));
            req.setVeg(SiteValidation.parseBool(r.get("veg"), true));
            req.setSignature(SiteValidation.parseBool(r.get("signature"), false));
            req.setSeasonalFromMonth(SiteValidation.parseInt(r.get("seasonalfrommonth")));
            req.setSeasonalToMonth(SiteValidation.parseInt(r.get("seasonaltomonth")));
            req.setPriceConfirmed(SiteValidation.parseBool(r.get("priceconfirmed"), false));
            req.setSortOrder(SiteValidation.parseInt(r.get("sortorder")));
            List<String> errors = validateFlags(req);
            if (!errors.isEmpty()) {
                result.addError(row, String.join(" ", errors));
                continue;
            }
            MenuItemFlags f = flagsRepository.findByProductId(p.getId())
                    .orElse(MenuItemFlags.builder().productId(p.getId()).build());
            applyFlags(f, req);
            flagsRepository.save(f);
            result.setCreated(result.getCreated() + 1);
        }
        auditService.record("MENU_FLAGS_IMPORTED", "SUCCESS", "PRODUCT", null,
                "created=" + result.getCreated() + " failed=" + result.getFailed());
        return result;
    }

    private static List<String> validateFlags(FlagsRequest req) {
        List<String> e = new ArrayList<>();
        if (req == null) {
            e.add("Request body is required.");
            return e;
        }
        if (req.getNameMr() != null && req.getNameMr().trim().length() > 120) {
            e.add("Marathi name can be at most 120 characters.");
        }
        Integer from = req.getSeasonalFromMonth();
        Integer to = req.getSeasonalToMonth();
        if ((from == null) != (to == null)) {
            e.add("Give both seasonal months or neither.");
        }
        if ((from != null && (from < 1 || from > 12)) || (to != null && (to < 1 || to > 12))) {
            e.add("Seasonal months must be 1–12.");
        }
        if (req.getSortOrder() != null && (req.getSortOrder() < 0 || req.getSortOrder() > 9999)) {
            e.add("Sort order must be 0–9999.");
        }
        return e;
    }

    private static void applyFlags(MenuItemFlags f, FlagsRequest req) {
        f.setNameMr(SiteValidation.trimToNull(req.getNameMr()));
        f.setVeg(req.getVeg() == null || req.getVeg());
        f.setSignature(Boolean.TRUE.equals(req.getSignature()));
        f.setSeasonalFromMonth(req.getSeasonalFromMonth());
        f.setSeasonalToMonth(req.getSeasonalToMonth());
        f.setPriceConfirmed(Boolean.TRUE.equals(req.getPriceConfirmed()));
        f.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        f.setUpdatedAt(Instant.now());
    }

    private static FlagsView toFlagsView(Product p, MenuItemFlags f) {
        return new FlagsView(p.getId(), p.getName(), p.getSlug(), p.getCategory(), p.getPrice(), p.isActive(),
                f == null ? null : f.getNameMr(), f == null || f.isVeg(), f != null && f.isSignature(),
                f == null ? null : f.getSeasonalFromMonth(), f == null ? null : f.getSeasonalToMonth(),
                f != null && f.isPriceConfirmed(), f == null ? 0 : f.getSortOrder());
    }

    // ── DTOs ──

    @Data
    public static class PickupRequest {
        private String mode;
        private Boolean asap;
        private String pickupAt;
        private Integer tableNo;
        private String name;
        private String phone;
        private String note;
    }

    @Data
    public static class FlagsRequest {
        private String nameMr;
        private Boolean veg;
        private Boolean signature;
        private Integer seasonalFromMonth;
        private Integer seasonalToMonth;
        private Boolean priceConfirmed;
        private Integer sortOrder;
    }

    public record MenuItem(Long id, String itemType, String slug, String name, String nameMr, String description,
                           BigDecimal price, String imageUrl, String category, boolean veg, boolean signature,
                           boolean seasonal, Integer seasonalFromMonth, Integer seasonalToMonth, boolean available,
                           boolean priceConfirmed, int sortOrder) {
    }

    public record MenuCategory(String name, List<MenuItem> items) {
    }

    public record MenuView(boolean open, String nextOpensAt, String lastOrderAt, boolean allPricesConfirmed,
                           String workflowCode, List<MenuCategory> categories) {
    }

    public record SlotsView(boolean open, String asapAt, String nextOpensAt, List<String> slots) {
    }

    public record PreparedPickup(String token, String summary, String pickupAt, String workflowCode) {
    }

    public record PickupView(Long orderId, String mode, boolean asap, String pickupAt, Integer tableNo, String name,
                             String phone, String note, String summary) {
    }

    public record AdminPickupView(Long orderId, String orderNumber, String stageCode, PickupView pickup) {
    }

    public record FlagsView(Long productId, String name, String slug, String category, BigDecimal price,
                            boolean active, String nameMr, boolean veg, boolean signature, Integer seasonalFromMonth,
                            Integer seasonalToMonth, boolean priceConfirmed, int sortOrder) {
    }
}
