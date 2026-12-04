package io.github.gumitrio.backend.item.controller;

import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.item.dto.*;
import io.github.gumitrio.backend.item.service.ItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemController {
    private final ItemService itemService;

    @GetMapping
    public PageResponse<ItemSummaryResponse> getItems(@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return itemService.findItems(pageable);
    }

    @GetMapping("/{itemId}")
    public ItemResponse getItem(@PathVariable Long itemId) {
        return itemService.findItem(itemId);
    }

    @PostMapping
    public ResponseEntity<ItemCreateResponse> createItem(@Valid @RequestBody ItemCreateRequest request) {
        ItemCreateResponse response = itemService.createItem(request);
        return ResponseEntity.created(URI.create("/api/items/" + response.itemId())).body(response);
    }

    @PatchMapping("/{itemId}")
    public ResponseEntity<Void> updateItem(@PathVariable Long itemId, @Valid @RequestBody ItemUpdateRequest request) {
        itemService.updateItem(itemId, request);
        return ResponseEntity.ok().build();
    }
}
