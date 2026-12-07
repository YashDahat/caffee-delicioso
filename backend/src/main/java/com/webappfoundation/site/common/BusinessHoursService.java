package com.webappfoundation.site.common;

import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * CAFFEE DELICIOSO opening hours (Asia/Kolkata): Mon–Sat 8:00 AM – 2:00 AM (next day), Sun 8:30 AM – 2:00 AM.
 * Between 00:00 and 01:59 the cafe is open under the PREVIOUS day's hours, so every moment maps to a
 * "business day". Last seating 00:30, last order-ahead pickup 01:40.
 */
@Service
public class BusinessHoursService {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    public static final LocalTime CLOSE = LocalTime.of(2, 0);
    public static final LocalTime LAST_SEATING = LocalTime.of(0, 30);
    public static final LocalTime LAST_PICKUP = LocalTime.of(1, 40);

    public LocalTime openingTime(LocalDate businessDay) {
        return businessDay.getDayOfWeek() == DayOfWeek.SUNDAY ? LocalTime.of(8, 30) : LocalTime.of(8, 0);
    }

    public LocalDateTime opensAt(LocalDate businessDay) {
        return businessDay.atTime(openingTime(businessDay));
    }

    public LocalDateTime closesAt(LocalDate businessDay) {
        return businessDay.plusDays(1).atTime(CLOSE);
    }

    public LocalDateTime lastSeatingAt(LocalDate businessDay) {
        return businessDay.plusDays(1).atTime(LAST_SEATING);
    }

    public LocalDateTime lastPickupAt(LocalDate businessDay) {
        return businessDay.plusDays(1).atTime(LAST_PICKUP);
    }

    public LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }

    /** The business day a local moment belongs to: 00:00–01:59 belong to the previous day. */
    public LocalDate businessDayOf(LocalDateTime t) {
        return t.toLocalTime().isBefore(CLOSE) ? t.toLocalDate().minusDays(1) : t.toLocalDate();
    }

    public LocalDate businessDayOf(Instant i) {
        return businessDayOf(LocalDateTime.ofInstant(i, ZONE));
    }

    public LocalDate today() {
        return businessDayOf(now());
    }

    public boolean isOpen(LocalDateTime t) {
        LocalDate d = businessDayOf(t);
        return !t.isBefore(opensAt(d)) && t.isBefore(closesAt(d));
    }

    public boolean isOpen(Instant i) {
        return isOpen(LocalDateTime.ofInstant(i, ZONE));
    }

    /** Business day + wall-clock time ("00:30" is the next calendar day) to an actual local date-time. */
    public LocalDateTime toLocal(LocalDate businessDay, LocalTime wallClock) {
        return wallClock.isBefore(CLOSE) ? businessDay.plusDays(1).atTime(wallClock) : businessDay.atTime(wallClock);
    }

    /** 30-minute seating slots from opening to the 00:30 last seating (inclusive). */
    public List<LocalDateTime> bookingSlots(LocalDate businessDay) {
        List<LocalDateTime> slots = new ArrayList<>();
        LocalDateTime t = opensAt(businessDay);
        LocalDateTime last = lastSeatingAt(businessDay);
        while (!t.isAfter(last)) {
            slots.add(t);
            t = t.plusMinutes(30);
        }
        return slots;
    }

    /** 15-minute pickup slots from {@code from} (rounded up) to the 01:40 last pickup. */
    public List<LocalDateTime> pickupSlots(LocalDate businessDay, LocalDateTime from) {
        List<LocalDateTime> slots = new ArrayList<>();
        LocalDateTime start = from.isBefore(opensAt(businessDay)) ? opensAt(businessDay) : from;
        int rem = start.getMinute() % 15;
        LocalDateTime t = start.withSecond(0).withNano(0);
        if (rem != 0 || start.getSecond() != 0 || start.getNano() != 0) {
            t = t.plusMinutes(15 - rem);
        }
        LocalDateTime last = lastPickupAt(businessDay);
        while (!t.isAfter(last)) {
            slots.add(t);
            t = t.plusMinutes(15);
        }
        return slots;
    }

    public HoursInfo hoursInfo() {
        LocalDateTime now = now();
        LocalDate d = businessDayOf(now);
        boolean open = isOpen(now);
        List<DayHours> weekly = new ArrayList<>();
        for (DayOfWeek dow : DayOfWeek.values()) {
            String openAt = dow == DayOfWeek.SUNDAY ? "08:30" : "08:00";
            weekly.add(new DayHours(dow.name(), openAt, "02:00"));
        }
        return new HoursInfo(open, ZONE.getId(), d.toString(),
                opensAt(d).toString(), closesAt(d).toString(), lastPickupAt(d).toString(),
                lastSeatingAt(d).toString(), open ? null : opensAt(d).toString(), weekly);
    }

    /** Public hours payload. All date-times are Asia/Kolkata local ISO strings. */
    public record HoursInfo(boolean open, String timezone, String businessDate, String opensAt, String closesAt,
                            String lastOrderAt, String lastSeatingAt, String nextOpensAt, List<DayHours> weekly) {
    }

    /** One weekday's hours; {@code close} is on the following calendar day. */
    public record DayHours(String day, String open, String close) {
    }
}
