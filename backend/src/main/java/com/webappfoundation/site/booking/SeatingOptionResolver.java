package com.webappfoundation.site.booking;

import com.webappfoundation.catalog.CatalogItemResolver;
import com.webappfoundation.dto.CatalogItemDto;
import com.webappfoundation.site.common.SiteConstants;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maps SeatingOption to the universal catalog contract (itemType "SEATING", ₹0, workflow TABLE_BOOKING). */
@Component
public class SeatingOptionResolver implements CatalogItemResolver {

    private final SeatingOptionRepository repository;

    public SeatingOptionResolver(SeatingOptionRepository repository) {
        this.repository = repository;
    }

    @Override
    public String itemType() {
        return SiteConstants.ITEM_SEATING;
    }

    @Override
    public List<CatalogItemDto> resolve(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return repository.findByIdIn(ids).stream()
                .filter(SeatingOption::isActive)
                .map(SeatingOptionResolver::toDto)
                .toList();
    }

    static CatalogItemDto toDto(SeatingOption s) {
        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("code", s.getCode());
        attrs.put("minParty", s.getMinParty());
        attrs.put("maxParty", s.getMaxParty());
        attrs.put("workFriendly", s.isWorkFriendly());
        attrs.put("maxDurationMinutes", s.getMaxDurationMinutes());
        return CatalogItemDto.builder()
                .itemType(SiteConstants.ITEM_SEATING)
                .itemId(s.getId())
                .name(s.getName())
                .description(s.getDescription())
                .price(s.getPrice() == null ? BigDecimal.ZERO : s.getPrice())
                .priceUnit("per booking")
                .imageUrl(s.getImageUrl())
                .slug(s.getCode().toLowerCase())
                .detailPath("/book")
                .category("Seating")
                .active(s.isActive())
                .cartable(true)
                .workflowCode(s.getWorkflowCode() == null || s.getWorkflowCode().isBlank()
                        ? SiteConstants.WF_TABLE_BOOKING : s.getWorkflowCode())
                .attributes(attrs)
                .build();
    }
}
