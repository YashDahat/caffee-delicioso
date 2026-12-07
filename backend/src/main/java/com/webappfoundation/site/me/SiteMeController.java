package com.webappfoundation.site.me;

import com.webappfoundation.model.Order;
import com.webappfoundation.model.WorkflowStage;
import com.webappfoundation.repository.OrderFeedbackRepository;
import com.webappfoundation.repository.OrderRepository;
import com.webappfoundation.security.CurrentUser;
import com.webappfoundation.service.WorkflowService;
import com.webappfoundation.site.booking.BookingService;
import com.webappfoundation.site.common.SiteConstants;
import com.webappfoundation.site.common.SiteValidation;
import com.webappfoundation.site.suggestion.SuggestionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Signed-in "welcome back" data: visit stamps and one useful next step. */
@RestController
@RequestMapping("/api/v1/site/me")
public class SiteMeController {

    private static final int STAMPS_PER_CARD = 10;

    private final OrderRepository orderRepository;
    private final OrderFeedbackRepository feedbackRepository;
    private final WorkflowService workflowService;
    private final BookingService bookingService;
    private final SuggestionService suggestionService;

    public SiteMeController(OrderRepository orderRepository, OrderFeedbackRepository feedbackRepository,
                            WorkflowService workflowService, BookingService bookingService,
                            SuggestionService suggestionService) {
        this.orderRepository = orderRepository;
        this.feedbackRepository = feedbackRepository;
        this.workflowService = workflowService;
        this.bookingService = bookingService;
        this.suggestionService = suggestionService;
    }

    @GetMapping("/stamps")
    public Stamps stamps(@CurrentUser Integer userId) {
        SiteValidation.requireUser(userId);
        int visits = (int) orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(o -> SiteConstants.SUCCESS_STAGES.contains(o.getCurrentStageCode()))
                .count();
        return new Stamps(visits, visits % STAMPS_PER_CARD, visits / STAMPS_PER_CARD, STAMPS_PER_CARD);
    }

    @GetMapping("/next-steps")
    public NextSteps nextSteps(@CurrentUser Integer userId) {
        SiteValidation.requireUser(userId);
        List<Order> orders = orderRepository.findByUserIdOrderByCreatedAtDesc(userId);
        Map<String, Map<String, WorkflowStage>> stageCache = new HashMap<>();
        List<ActiveOrder> active = new ArrayList<>();
        List<Long> feedbackPending = new ArrayList<>();
        Set<String> tried = new LinkedHashSet<>();
        ReorderHint reorder = null;
        for (Order o : orders) {
            tried.add(o.getWorkflowCode());
            WorkflowStage s = stage(stageCache, o.getWorkflowCode(), o.getCurrentStageCode());
            boolean terminal = s != null && s.isTerminal();
            if (!terminal) {
                active.add(new ActiveOrder(o.getId(), o.getOrderNumber(), o.getWorkflowCode(), o.getCurrentStageCode(),
                        s == null ? o.getCurrentStageCode() : s.getLabel()));
            }
            boolean success = SiteConstants.SUCCESS_STAGES.contains(o.getCurrentStageCode());
            if (success && !feedbackRepository.existsByOrderId(o.getId()) && feedbackPending.size() < 5) {
                feedbackPending.add(o.getId());
            }
            if (reorder == null && success && SiteConstants.WF_ORDER_AHEAD.equals(o.getWorkflowCode())) {
                List<ReorderLine> lines = o.getItems().stream()
                        .map(i -> new ReorderLine(i.getItemType(), i.getItemId(), i.getName(), i.getQuantity()))
                        .toList();
                reorder = new ReorderHint(o.getId(), o.getOrderNumber(), lines);
            }
        }
        return new NextSteps(bookingService.upcomingFor(userId), active, reorder, feedbackPending,
                new ArrayList<>(tried), suggestionService.hasSuggested(userId));
    }

    private WorkflowStage stage(Map<String, Map<String, WorkflowStage>> cache, String workflowCode, String stageCode) {
        Map<String, WorkflowStage> m = cache.computeIfAbsent(workflowCode, code -> {
            Map<String, WorkflowStage> byCode = new HashMap<>();
            for (WorkflowStage s : workflowService.stages(code)) {
                byCode.put(s.getCode(), s);
            }
            return byCode;
        });
        return stageCode == null ? null : m.get(stageCode);
    }

    public record Stamps(int completedVisits, int stampsOnCard, int cardsFilled, int stampsPerCard) {
    }

    public record ActiveOrder(Long orderId, String orderNumber, String workflowCode, String stageCode,
                              String stageLabel) {
    }

    public record ReorderLine(String itemType, Long itemId, String name, int quantity) {
    }

    public record ReorderHint(Long orderId, String orderNumber, List<ReorderLine> items) {
    }

    public record NextSteps(BookingService.UpcomingBooking upcomingBooking, List<ActiveOrder> activeOrders,
                            ReorderHint lastOrderAhead, List<Long> feedbackPendingOrderIds,
                            List<String> triedWorkflows, boolean hasSuggested) {
    }
}
