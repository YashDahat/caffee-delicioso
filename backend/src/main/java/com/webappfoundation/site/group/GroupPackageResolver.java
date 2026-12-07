package com.webappfoundation.site.group;

import com.webappfoundation.catalog.CatalogItemResolver;
import com.webappfoundation.dto.CatalogItemDto;
import com.webappfoundation.site.common.SiteConstants;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maps GroupPackage to the catalog contract (itemType "GROUP_PACKAGE", ₹0 request item, workflow GROUP_REQUEST). */
@Component
public class GroupPackageResolver implements CatalogItemResolver {

    private final GroupPackageRepository repository;

    public GroupPackageResolver(GroupPackageRepository repository) {
        this.repository = repository;
    }

    @Override
    public String itemType() {
        return SiteConstants.ITEM_GROUP_PACKAGE;
    }

    @Override
    public List<CatalogItemDto> resolve(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return repository.findByIdIn(ids).stream().filter(GroupPackage::isActive).map(GroupPackageResolver::toDto).toList();
    }

    static CatalogItemDto toDto(GroupPackage g) {
        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("code", g.getCode());
        attrs.put("minHeadcount", g.getMinHeadcount());
        attrs.put("maxHeadcount", g.getMaxHeadcount());
        return CatalogItemDto.builder()
                .itemType(SiteConstants.ITEM_GROUP_PACKAGE)
                .itemId(g.getId())
                .name(g.getName())
                .description(g.getDescription())
                .price(BigDecimal.ZERO)
                .priceUnit("request — we'll quote")
                .imageUrl(g.getImageUrl())
                .slug(g.getCode().toLowerCase())
                .detailPath("/groups")
                .category("Team orders & gatherings")
                .active(g.isActive())
                .cartable(true)
                .workflowCode(g.getWorkflowCode() == null || g.getWorkflowCode().isBlank()
                        ? SiteConstants.WF_GROUP_REQUEST : g.getWorkflowCode())
                .attributes(attrs)
                .build();
    }
}
