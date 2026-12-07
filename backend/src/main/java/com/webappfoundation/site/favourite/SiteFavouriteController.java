package com.webappfoundation.site.favourite;

import com.webappfoundation.catalog.CatalogService;
import com.webappfoundation.dto.CatalogItemDto;
import com.webappfoundation.security.CurrentUser;
import com.webappfoundation.site.common.SiteValidation;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

/** Signed-in favourites over any catalog item (menu items, seating, group request types). */
@RestController
@RequestMapping("/api/v1/site/favourites")
public class SiteFavouriteController {

    private final FavouriteRepository repository;
    private final CatalogService catalogService;

    public SiteFavouriteController(FavouriteRepository repository, CatalogService catalogService) {
        this.repository = repository;
        this.catalogService = catalogService;
    }

    @GetMapping
    public List<FavouriteView> list(@CurrentUser Integer userId) {
        SiteValidation.requireUser(userId);
        return repository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(f -> new FavouriteView(f.getId(), f.getItemType(), f.getItemId(), f.getCreatedAt(),
                        catalogService.resolveOne(f.getItemType(), f.getItemId())))
                .toList();
    }

    @PostMapping
    public FavouriteView add(@CurrentUser Integer userId, @RequestBody FavouriteRequest req) {
        SiteValidation.requireUser(userId);
        if (req == null || req.getItemType() == null || req.getItemId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "itemType and itemId are required");
        }
        String type = req.getItemType().trim();
        CatalogItemDto item = catalogService.resolveOne(type, req.getItemId());
        if (item == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "That item isn't available");
        }
        Favourite f = repository.findByUserIdAndItemTypeAndItemId(userId, type, req.getItemId())
                .orElseGet(() -> repository.save(Favourite.builder().userId(userId).itemType(type)
                        .itemId(req.getItemId()).createdAt(Instant.now()).build()));
        return new FavouriteView(f.getId(), f.getItemType(), f.getItemId(), f.getCreatedAt(), item);
    }

    @DeleteMapping("/{itemType}/{itemId}")
    public ResponseEntity<Void> remove(@CurrentUser Integer userId, @PathVariable String itemType,
                                       @PathVariable Long itemId) {
        SiteValidation.requireUser(userId);
        repository.findByUserIdAndItemTypeAndItemId(userId, itemType, itemId).ifPresent(repository::delete);
        return ResponseEntity.noContent().build();
    }

    @Data
    public static class FavouriteRequest {
        private String itemType;
        private Long itemId;
    }

    /** item = the live catalog item, or null if it is no longer available. */
    public record FavouriteView(Long id, String itemType, Long itemId, Instant createdAt, CatalogItemDto item) {
    }
}
