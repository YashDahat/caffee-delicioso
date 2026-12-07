package com.webappfoundation.site.common;

import com.webappfoundation.dto.LoyaltyEventRuleDto;
import com.webappfoundation.model.LoyaltyEventType;
import com.webappfoundation.service.LoyaltyConfigService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Public, read-only "ways to earn" — the live earnsCoins rules from the loyalty engine (never hard-coded). */
@RestController
@RequestMapping("/api/v1/site")
public class SiteEarnRulesController {

    private static final Map<LoyaltyEventType, String> LABELS = Map.of(
            LoyaltyEventType.REVIEW, "Rate something you tried",
            LoyaltyEventType.REVIEW_MEDIA, "Add a photo to your review",
            LoyaltyEventType.REFERRAL_PURCHASE, "A friend you referred places their first order",
            LoyaltyEventType.REFERRAL_SIGNUP, "A friend you referred joins",
            LoyaltyEventType.FEEDBACK, "Tell us how a visit or order went",
            LoyaltyEventType.SUGGESTION, "Suggest an idea for the cafe",
            LoyaltyEventType.SIGNUP, "Join CAFFEE DELICIOSO",
            LoyaltyEventType.PROFILE_COMPLETE, "Complete your profile",
            LoyaltyEventType.SHARE_CLICK, "Share the cafe with a friend",
            LoyaltyEventType.NOTIF_OPT_IN, "Turn on updates");

    private final LoyaltyConfigService loyaltyConfigService;

    public SiteEarnRulesController(LoyaltyConfigService loyaltyConfigService) {
        this.loyaltyConfigService = loyaltyConfigService;
    }

    @GetMapping("/earn-rules")
    public List<EarnRule> earnRules() {
        return loyaltyConfigService.listEventRules().stream()
                .filter(LoyaltyEventRuleDto::isEarnsCoins)
                .filter(r -> r.getEventType() != null && r.getEventType() != LoyaltyEventType.PURCHASE)
                .map(r -> new EarnRule(r.getEventType().name(), label(r.getEventType()),
                        r.getPoints() == null ? BigDecimal.ZERO : r.getPoints(), r.getPerDayCap(), r.isOnceOnly()))
                .toList();
    }

    private static String label(LoyaltyEventType t) {
        String l = LABELS.get(t);
        if (l != null) {
            return l;
        }
        String s = t.name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** coins = coins credited per qualifying action; perDayCap null = no daily cap. */
    public record EarnRule(String eventType, String label, BigDecimal coins, Integer perDayCap, boolean onceOnly) {
    }
}
