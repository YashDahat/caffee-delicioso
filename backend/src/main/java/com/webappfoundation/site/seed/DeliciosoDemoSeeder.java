package com.webappfoundation.site.seed;

import com.webappfoundation.model.Product;
import com.webappfoundation.repository.ProductRepository;
import com.webappfoundation.site.booking.SeatingOption;
import com.webappfoundation.site.booking.SeatingOptionRepository;
import com.webappfoundation.site.common.SiteConstants;
import com.webappfoundation.site.group.GroupPackage;
import com.webappfoundation.site.group.GroupPackageRepository;
import com.webappfoundation.site.orderahead.MenuItemFlags;
import com.webappfoundation.site.orderahead.MenuItemFlagsRepository;
import com.webappfoundation.site.settings.SiteSetting;
import com.webappfoundation.site.settings.SiteSettingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Seeds CAFFEE DELICIOSO's starting data: seating options, group request types, the order-ahead menu (all prices
 * are PLACEHOLDERS — priceConfirmed=false until the owner confirms) and site settings. Idempotent: every row is
 * checked by its natural key first, so a second boot never duplicates or overwrites admin edits.
 */
@Component
public class DeliciosoDemoSeeder {

    private static final Logger log = LoggerFactory.getLogger(DeliciosoDemoSeeder.class);

    private final SeatingOptionRepository seatingRepository;
    private final GroupPackageRepository packageRepository;
    private final ProductRepository productRepository;
    private final MenuItemFlagsRepository flagsRepository;
    private final SiteSettingRepository settingRepository;

    public DeliciosoDemoSeeder(SeatingOptionRepository seatingRepository, GroupPackageRepository packageRepository,
                               ProductRepository productRepository, MenuItemFlagsRepository flagsRepository,
                               SiteSettingRepository settingRepository) {
        this.seatingRepository = seatingRepository;
        this.packageRepository = packageRepository;
        this.productRepository = productRepository;
        this.flagsRepository = flagsRepository;
        this.settingRepository = settingRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(20)
    public void seed() {
        try {
            seedSeating();
            seedGroupPackages();
            seedMenu();
            seedSettings();
        } catch (RuntimeException e) {
            log.error("CAFFEE DELICIOSO demo seeding failed: {}", e.getMessage());
        }
    }

    // ── Seating (capacities are editable estimates) ──

    private void seedSeating() {
        seat("WORK_DESK", "Power-socket work desk",
                "A desk next to a power socket for laptop work. Book up to a 4-hour work session.", 1, 2, 6, true, 240, 1);
        seat("QUIET_CORNER", "Quiet corner",
                "A calmer corner for reading, calls or a slow coffee.", 1, 2, 4, true, 180, 2);
        seat("GROUP_LOUNGE", "Group lounge",
                "Sofa seating for friends and study groups.", 4, 8, 2, false, 180, 3);
        seat("OUTDOOR_TABLE", "Outdoor table",
                "A table outside for an evening coffee or a late-night bite.", 2, 4, 4, false, 180, 4);
    }

    private void seat(String code, String name, String description, int min, int max, int capacity, boolean work,
                      int maxDuration, int sort) {
        if (seatingRepository.existsByCode(code)) {
            return;
        }
        Instant now = Instant.now();
        seatingRepository.save(SeatingOption.builder()
                .code(code).name(name).description(description).minParty(min).maxParty(max)
                .capacityPerSlot(capacity).workFriendly(work).maxDurationMinutes(maxDuration).active(true)
                .sortOrder(sort).workflowCode(SiteConstants.WF_TABLE_BOOKING).price(BigDecimal.ZERO)
                .createdAt(now).updatedAt(now).build());
    }

    // ── Group request types (₹0 request items) ──

    private void seedGroupPackages() {
        pkg("OFFICE_ORDER", "Office coffee & snack order (10+ people)",
                "Coffee, cold coffee and bakes for your team — pickup, delivery nearby, or come over. Tell us the "
                        + "headcount and budget and we'll send a plan and price.", 10, 60, 1);
        pkg("LOUNGE_GATHERING", "Private gathering in the group lounge",
                "Birthdays, catch-ups and small celebrations in our group lounge. We'll suggest a menu and price.",
                6, 16, 2);
        pkg("STUDY_EVENING", "Study group evening",
                "An evening table block for your study group with coffee and snacks on the way.", 6, 16, 3);
    }

    private void pkg(String code, String name, String description, int min, int max, int sort) {
        if (packageRepository.existsByCode(code)) {
            return;
        }
        Instant now = Instant.now();
        packageRepository.save(GroupPackage.builder()
                .code(code).name(name).description(description).minHeadcount(min).maxHeadcount(max).active(true)
                .sortOrder(sort).workflowCode(SiteConstants.WF_GROUP_REQUEST).createdAt(now).updatedAt(now).build());
    }

    // ── Order-ahead menu (placeholder prices) ──

    private void seedMenu() {
        item("espresso", "Espresso", "Espresso bar", "120", "A short, strong shot.", false, null, null, 1);
        item("cappuccino", "Cappuccino", "Espresso bar", "170", "Espresso with steamed milk and foam.", false, null, null, 2);
        item("hazelnut-mocha", "Hazelnut Mocha", "Espresso bar", "210", "Espresso, chocolate and hazelnut — a house favourite.",
                true, null, null, 3);
        item("iced-espresso", "Iced Espresso", "Cold coffee", "170", "Espresso over ice.", true, null, null, 1);
        item("cold-coffee", "Cold Coffee", "Cold coffee", "200", "Classic blended cold coffee.", false, null, null, 2);
        item("korean-cream-cheese-bun", "Korean Cream Cheese Bun", "Korean buns & bakes", "220",
                "Soft garlic bun filled with sweet cream cheese.", true, null, null, 1);
        item("butter-croissant", "Butter Croissant", "Korean buns & bakes", "160", "Flaky, buttery croissant.",
                false, null, null, 2);
        item("blueberry-cheesecake", "Blueberry Cheesecake", "Desserts", "260", "Creamy cheesecake with blueberry topping.",
                true, null, null, 1);
        item("mango-ice-cream-with-mango-cubes", "Mango Ice Cream with Mango Cubes", "Desserts", "200",
                "Mango ice cream with fresh mango cubes — in season April to June.", false, 4, 6, 2);
        item("midnight-bundle-korean-bun-hazelnut-mocha", "Midnight bundle: Korean bun + Hazelnut Mocha",
                "Midnight bundles", "399", "A Korean Cream Cheese Bun with a Hazelnut Mocha.", false, null, null, 1);
        item("desk-fuel-cappuccino-croissant", "Desk fuel: Cappuccino + Croissant", "Midnight bundles", "299",
                "A Cappuccino with a Butter Croissant for a work session.", false, null, null, 2);
    }

    private void item(String slug, String name, String category, String price, String description, boolean signature,
                      Integer seasonalFrom, Integer seasonalTo, int sort) {
        Product p = productRepository.findBySlug(slug).orElse(null);
        if (p == null) {
            Instant now = Instant.now();
            List<String> features = new ArrayList<>();
            features.add("Vegetarian");
            if (signature) {
                features.add("House signature");
            }
            p = productRepository.save(Product.builder()
                    .name(name).slug(slug).description(description).price(new BigDecimal(price))
                    .category(category).features(features).active(true)
                    .workflowCode(SiteConstants.WF_ORDER_AHEAD)
                    .createdAt(now).updatedAt(now).build());
        }
        if (flagsRepository.findByProductId(p.getId()).isEmpty()) {
            flagsRepository.save(MenuItemFlags.builder()
                    .productId(p.getId()).veg(true).signature(signature)
                    .seasonalFromMonth(seasonalFrom).seasonalToMonth(seasonalTo)
                    .priceConfirmed(false).sortOrder(sort).updatedAt(Instant.now()).build());
        }
    }

    // ── Site settings (unknown facts left blank so the UI hides them) ──

    private void seedSettings() {
        setting("whatsappNumber", "WhatsApp number", "+917507657070");
        setting("phone", "Phone", "+91 75076 57070");
        setting("workWifi", "Work Wi-Fi", null);
        setting("workSockets", "Power sockets", null);
        setting("quietHours", "Quiet hours", null);
        setting("swiggyUrl", "Swiggy link", null);
    }

    private void setting(String key, String label, String value) {
        if (settingRepository.findBySettingKey(key).isPresent()) {
            return;
        }
        settingRepository.save(SiteSetting.builder().settingKey(key).label(label).settingValue(value)
                .publicVisible(true).updatedAt(Instant.now()).build());
    }
}
