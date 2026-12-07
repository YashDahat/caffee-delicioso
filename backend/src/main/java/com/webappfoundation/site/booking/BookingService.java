package com.webappfoundation.site.booking;

import com.webappfoundation.connector.OrderItemSnapshot;
import com.webappfoundation.model.Order;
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
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Table & desk booking rules: opening hours (last seating 00:30, close 02:00), 14-day window, blackout days,
 * party size per seating, durations (4h work session for desks only) and capacity per slot. Capacity counts
 * placed bookings whose order is still in a seat-holding stage (not CANCELLED / NO_SHOW / COMPLETED).
 * Re-validated inside checkout by the {@code delicioso.details} connector.
 */
@Service
public class BookingService {

    public static final List<Integer> DURATIONS = List.of(60, 120, 180, 240);

    private final SeatingOptionRepository seatingRepository;
    private final BlackoutDateRepository blackoutRepository;
    private final BookingDetailsRepository detailsRepository;
    private final BusinessHoursService hours;
    private final OrderDetailsLinker linker;

    public BookingService(SeatingOptionRepository seatingRepository, BlackoutDateRepository blackoutRepository,
                          BookingDetailsRepository detailsRepository, BusinessHoursService hours,
                          OrderDetailsLinker linker) {
        this.seatingRepository = seatingRepository;
        this.blackoutRepository = blackoutRepository;
        this.detailsRepository = detailsRepository;
        this.hours = hours;
        this.linker = linker;
    }

    // ── Public reads ──

    public List<SeatingView> publicSeating() {
        return seatingRepository.findByActiveTrueOrderBySortOrderAsc().stream().map(BookingService::toView).toList();
    }

    public static SeatingView toView(SeatingOption s) {
        List<Integer> durations = DURATIONS.stream().filter(d -> d <= s.getMaxDurationMinutes()).toList();
        return new SeatingView(s.getId(), SiteConstants.ITEM_SEATING, s.getCode(), s.getName(), s.getDescription(),
                s.getMinParty(), s.getMaxParty(), s.getCapacityPerSlot(), s.isWorkFriendly(), s.getMaxDurationMinutes(),
                durations, s.isActive(), s.getSortOrder(), s.getImageUrl(),
                s.getWorkflowCode() == null ? SiteConstants.WF_TABLE_BOOKING : s.getWorkflowCode());
    }

    public AvailabilityView availability(String dateStr, String seatingCode, Integer partySize, Integer durationMinutes) {
        LocalDate date = SiteValidation.parseDate(dateStr);
        if (date == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "date must be YYYY-MM-DD");
        }
        SeatingOption opt = seatingRepository.findByCode(seatingCode == null ? "" : seatingCode.trim())
                .filter(SeatingOption::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown seating option"));
        int dur = durationMinutes == null ? 60 : durationMinutes;
        LocalDate today = hours.today();
        boolean inRange = !date.isBefore(today) && !date.isAfter(today.plusDays(14));
        String blackoutReason = blackoutRepository.findByBlackoutDate(date)
                .map(b -> b.getReason() == null || b.getReason().isBlank() ? "Closed for bookings" : b.getReason())
                .orElse(null);
        List<BookingDetails> holding = holdingBookings(date, opt.getCode());
        LocalDateTime now = hours.now();
        LocalDateTime close = hours.closesAt(date);
        List<SlotView> slots = new ArrayList<>();
        for (LocalDateTime start : hours.bookingSlots(date)) {
            LocalDateTime end = start.plusMinutes(dur);
            String reason = null;
            if (!inRange) {
                reason = "OUT_OF_RANGE";
            } else if (blackoutReason != null) {
                reason = "BLACKOUT";
            } else if (start.isBefore(now)) {
                reason = "PAST";
            } else if (!DURATIONS.contains(dur) || dur > opt.getMaxDurationMinutes()) {
                reason = "DURATION";
            } else if (end.isAfter(close)) {
                reason = "PAST_CLOSING";
            } else if (partySize != null && (partySize < opt.getMinParty() || partySize > opt.getMaxParty())) {
                reason = "PARTY_SIZE";
            }
            int used = countOverlapping(holding, start, end);
            int remaining = Math.max(0, opt.getCapacityPerSlot() - used);
            if (reason == null && remaining == 0) {
                reason = "FULL";
            }
            slots.add(new SlotView(SiteValidation.hhmm(start.toLocalTime()), start.toString(), reason == null,
                    remaining, reason));
        }
        return new AvailabilityView(date.toString(), opt.getCode(), dur, blackoutReason, slots);
    }

    /** "Desks free right now": remaining capacity per seating option for the current 30-minute slot. */
    public FreeNowView freeNow() {
        LocalDateTime now = hours.now();
        boolean open = hours.isOpen(now);
        LocalDate day = hours.businessDayOf(now);
        LocalDateTime slot = now.withSecond(0).withNano(0).withMinute(now.getMinute() < 30 ? 0 : 30);
        LocalDateTime end = slot.plusMinutes(30);
        List<FreeNowOption> options = new ArrayList<>();
        for (SeatingOption s : seatingRepository.findByActiveTrueOrderBySortOrderAsc()) {
            int free = 0;
            if (open) {
                int used = countOverlapping(holdingBookings(day, s.getCode()), slot, end);
                free = Math.max(0, s.getCapacityPerSlot() - used);
            }
            options.add(new FreeNowOption(s.getCode(), s.getName(), s.isWorkFriendly(), s.getCapacityPerSlot(), free));
        }
        return new FreeNowView(open, day.toString(), SiteValidation.hhmm(slot.toLocalTime()), options);
    }

    // ── Validate / prepare ──

    public SiteValidationResult validate(BookingRequest req) {
        return SiteValidationResult.of(check(req).errors);
    }

    @Transactional
    public PreparedDetails prepare(Integer userId, BookingRequest req) {
        SiteValidation.requireUser(userId);
        Checked c = check(req);
        if (!c.errors.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, String.join(" ", c.errors));
        }
        Instant now = Instant.now();
        BookingDetails d = detailsRepository.save(BookingDetails.builder()
                .token(SiteConstants.TOKEN_BOOKING + UUID.randomUUID())
                .userId(userId)
                .status(DetailsStatus.DRAFT)
                .bookingDate(c.date)
                .slotStart(c.slot)
                .startAt(c.start)
                .endAt(c.end)
                .durationMinutes(c.duration)
                .partySize(c.party)
                .seatingCode(c.option.getCode())
                .seatingName(c.option.getName())
                .guestName(c.name)
                .phone(c.phone)
                .notes(c.notes)
                .createdAt(now)
                .updatedAt(now)
                .build());
        return new PreparedDetails(d.getToken(), summary(d), SiteConstants.ITEM_SEATING, c.option.getId(),
                SiteConstants.WF_TABLE_BOOKING);
    }

    /** Called by the checkout connector inside OrderService.placeOrder's transaction. Returns the summary label. */
    @Transactional
    public String consumeForCheckout(String token, Integer userId, List<OrderItemSnapshot> items) {
        BookingDetails d = detailsRepository.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Your booking details have expired — please fill in the booking form again."));
        if (userId == null || !userId.equals(d.getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "These booking details belong to another account");
        }
        if (d.getStatus() == DetailsStatus.PLACED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This booking has already been placed.");
        }
        if (items == null || items.size() != 1 || !SiteConstants.ITEM_SEATING.equals(items.get(0).getItemType())
                || items.get(0).getQuantity() != 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A booking checks out on its own: exactly one seating option, quantity 1.");
        }
        SeatingOption opt = seatingRepository.findById(items.get(0).getItemId()).orElse(null);
        if (opt == null || !opt.getCode().equals(d.getSeatingCode())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The seating in your cart doesn't match your booking details.");
        }
        Checked c = check(toRequest(d));
        if (!c.errors.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.join(" ", c.errors));
        }
        d.setStatus(DetailsStatus.PLACED);
        d.setUpdatedAt(Instant.now());
        detailsRepository.save(d);
        return "Booking: " + summary(d);
    }

    // ── Order linking / reads ──

    @Transactional
    public Optional<BookingDetails> forOrder(Order order) {
        if (order == null || order.getId() == null) {
            return Optional.empty();
        }
        Optional<BookingDetails> byId = detailsRepository.findFirstByOrderId(order.getId());
        if (byId.isPresent()) {
            return byId;
        }
        String token = OrderDetailsLinker.tokenOf(order, SiteConstants.TOKEN_BOOKING);
        if (token == null) {
            return Optional.empty();
        }
        return detailsRepository.findByToken(token).map(d -> {
            d.setOrderId(order.getId());
            return detailsRepository.save(d);
        });
    }

    public Order resolveOrder(BookingDetails d) {
        if (d.getOrderId() != null) {
            return linker.order(d.getOrderId()).orElse(null);
        }
        Order o = linker.orderForToken(d.getToken()).orElse(null);
        if (o != null) {
            d.setOrderId(o.getId());
            detailsRepository.save(d);
        }
        return o;
    }

    /** Next upcoming seat-holding booking for the user, or null. */
    public UpcomingBooking upcomingFor(Integer userId) {
        LocalDateTime now = hours.now();
        for (BookingDetails d : detailsRepository.findByUserIdAndStatusOrderByStartAtAsc(userId, DetailsStatus.PLACED)) {
            if (d.getEndAt().isBefore(now)) {
                continue;
            }
            Order o = resolveOrder(d);
            if (o != null && !SiteConstants.NOT_HOLDING_STAGES.contains(o.getCurrentStageCode())) {
                return new UpcomingBooking(o.getId(), o.getOrderNumber(), o.getCurrentStageCode(), view(d));
            }
        }
        return null;
    }

    public List<AdminBookingView> adminList(String dateStr) {
        LocalDate date = SiteValidation.parseDate(dateStr);
        List<BookingDetails> rows = date != null
                ? detailsRepository.findByBookingDateAndStatusOrderByStartAtAsc(date, DetailsStatus.PLACED)
                : detailsRepository.findByStatusOrderByStartAtDesc(DetailsStatus.PLACED).stream().limit(300).toList();
        List<AdminBookingView> out = new ArrayList<>();
        for (BookingDetails d : rows) {
            Order o = resolveOrder(d);
            out.add(new AdminBookingView(o == null ? null : o.getId(), o == null ? null : o.getOrderNumber(),
                    o == null ? null : o.getCurrentStageCode(), view(d)));
        }
        return out;
    }

    public BookingView view(BookingDetails d) {
        return new BookingView(d.getOrderId(), d.getBookingDate().toString(), SiteValidation.hhmm(d.getSlotStart()),
                d.getStartAt().toString(), d.getEndAt().toString(), d.getDurationMinutes(), d.getPartySize(),
                d.getSeatingCode(), d.getSeatingName(), d.getGuestName(), d.getPhone(), d.getNotes(), summary(d));
    }

    public String summary(BookingDetails d) {
        int hrs = d.getDurationMinutes() / 60;
        return (d.getSeatingName() == null ? d.getSeatingCode() : d.getSeatingName())
                + " · " + d.getPartySize() + (d.getPartySize() == 1 ? " person" : " people")
                + " · " + SiteValidation.humanDate(d.getStartAt().toLocalDate()) + ", "
                + SiteValidation.humanTime(d.getStartAt())
                + " · " + hrs + (hrs == 1 ? " hour" : " hours");
    }

    // ── Core check ──

    private Checked check(BookingRequest r) {
        Checked c = new Checked();
        List<String> e = c.errors;
        if (r == null) {
            e.add("Booking details are required.");
            return c;
        }
        c.date = SiteValidation.parseDate(r.getDate());
        if (c.date == null) {
            e.add("Pick a date.");
        }
        c.slot = SiteValidation.parseTime(r.getSlotStart());
        if (c.slot == null) {
            e.add("Pick a time slot.");
        } else if (c.slot.getMinute() % 30 != 0) {
            e.add("Time slots start on the hour or half hour.");
        }
        String code = SiteValidation.trimToNull(r.getSeatingCode());
        c.option = code == null ? null : seatingRepository.findByCode(code).filter(SeatingOption::isActive).orElse(null);
        if (c.option == null) {
            e.add("Choose a seating option.");
        }
        Integer dur = r.getDurationMinutes();
        if (dur == null || !DURATIONS.contains(dur)) {
            e.add("Choose a duration of 1, 2, 3 or 4 hours.");
        } else {
            c.duration = dur;
            if (c.option != null && dur > c.option.getMaxDurationMinutes()) {
                e.add(dur == 240 ? "The 4-hour work session is for work desks only."
                        : "That duration is longer than " + c.option.getName() + " allows.");
            }
        }
        Integer party = r.getPartySize();
        if (party == null || party < 1 || party > 8) {
            e.add("Party size must be between 1 and 8.");
        } else {
            c.party = party;
            if (c.option != null && (party < c.option.getMinParty() || party > c.option.getMaxParty())) {
                e.add(c.option.getName() + " suits " + c.option.getMinParty() + "–" + c.option.getMaxParty()
                        + " people.");
            }
        }
        c.name = SiteValidation.checkName(r.getName(), e);
        c.phone = SiteValidation.checkPhone(r.getPhone(), e);
        c.notes = SiteValidation.checkOptionalText(r.getNotes(), 200, "Notes", e);

        if (c.date != null) {
            LocalDate today = hours.today();
            if (c.date.isBefore(today) || c.date.isAfter(today.plusDays(14))) {
                e.add("Bookings are open from today up to 14 days ahead.");
            } else {
                blackoutRepository.findByBlackoutDate(c.date).ifPresent(b -> e.add("We're not taking bookings on "
                        + SiteValidation.humanDate(c.date)
                        + (b.getReason() == null || b.getReason().isBlank() ? "" : " (" + b.getReason() + ")") + "."));
            }
        }
        if (c.date != null && c.slot != null && c.slot.getMinute() % 30 == 0) {
            c.start = hours.toLocal(c.date, c.slot);
            if (c.start.isBefore(hours.opensAt(c.date)) || c.start.isAfter(hours.lastSeatingAt(c.date))) {
                e.add("Pick a time between " + SiteValidation.humanTime(hours.opensAt(c.date))
                        + " and 12:30 AM (last seating).");
            } else if (c.start.isBefore(hours.now())) {
                e.add("That time has already passed — pick a later slot.");
            } else if (c.duration > 0) {
                c.end = c.start.plusMinutes(c.duration);
                if (c.end.isAfter(hours.closesAt(c.date))) {
                    e.add("That booking would run past closing at 2:00 AM — choose a shorter duration or an earlier slot.");
                }
            }
        }
        if (e.isEmpty() && c.option != null && c.end != null) {
            int used = countOverlapping(holdingBookings(c.date, c.option.getCode()), c.start, c.end);
            if (used >= c.option.getCapacityPerSlot()) {
                e.add("Sorry, " + c.option.getName() + " is fully booked at that time — try another slot.");
            }
        }
        return c;
    }

    private List<BookingDetails> holdingBookings(LocalDate date, String seatingCode) {
        List<BookingDetails> out = new ArrayList<>();
        for (BookingDetails d : detailsRepository.findByBookingDateAndSeatingCodeAndStatus(date, seatingCode,
                DetailsStatus.PLACED)) {
            Order o = resolveOrder(d);
            if (o != null && !SiteConstants.NOT_HOLDING_STAGES.contains(o.getCurrentStageCode())) {
                out.add(d);
            }
        }
        return out;
    }

    private static int countOverlapping(List<BookingDetails> bookings, LocalDateTime start, LocalDateTime end) {
        int n = 0;
        for (BookingDetails b : bookings) {
            if (b.getStartAt().isBefore(end) && b.getEndAt().isAfter(start)) {
                n++;
            }
        }
        return n;
    }

    private static BookingRequest toRequest(BookingDetails d) {
        BookingRequest r = new BookingRequest();
        r.setDate(d.getBookingDate().toString());
        r.setSlotStart(SiteValidation.hhmm(d.getSlotStart()));
        r.setDurationMinutes(d.getDurationMinutes());
        r.setPartySize(d.getPartySize());
        r.setSeatingCode(d.getSeatingCode());
        r.setName(d.getGuestName());
        r.setPhone(d.getPhone());
        r.setNotes(d.getNotes());
        return r;
    }

    private static final class Checked {
        private final List<String> errors = new ArrayList<>();
        private LocalDate date;
        private LocalTime slot;
        private LocalDateTime start;
        private LocalDateTime end;
        private SeatingOption option;
        private int duration;
        private int party;
        private String name;
        private String phone;
        private String notes;
    }

    // ── DTOs ──

    @Data
    public static class BookingRequest {
        private String date;
        private String slotStart;
        private Integer durationMinutes;
        private Integer partySize;
        private String seatingCode;
        private String name;
        private String phone;
        private String notes;
    }

    public record PreparedDetails(String token, String summary, String itemType, Long itemId, String workflowCode) {
    }

    public record SeatingView(Long id, String itemType, String code, String name, String description, int minParty,
                              int maxParty, int capacityPerSlot, boolean workFriendly, int maxDurationMinutes,
                              List<Integer> allowedDurations, boolean active, int sortOrder, String imageUrl,
                              String workflowCode) {
    }

    public record SlotView(String slotStart, String startAt, boolean available, int remaining, String reason) {
    }

    public record AvailabilityView(String date, String seatingCode, int durationMinutes, String blackoutReason,
                                   List<SlotView> slots) {
    }

    public record FreeNowOption(String code, String name, boolean workFriendly, int capacity, int free) {
    }

    public record FreeNowView(boolean open, String businessDate, String slotStart, List<FreeNowOption> options) {
    }

    public record BookingView(Long orderId, String date, String slotStart, String startAt, String endAt,
                              int durationMinutes, int partySize, String seatingCode, String seatingName, String name,
                              String phone, String notes, String summary) {
    }

    public record UpcomingBooking(Long orderId, String orderNumber, String stageCode, BookingView booking) {
    }

    public record AdminBookingView(Long orderId, String orderNumber, String stageCode, BookingView booking) {
    }
}
