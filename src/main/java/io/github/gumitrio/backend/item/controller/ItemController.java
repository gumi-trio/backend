package io.github.gumitrio.backend.item.controller;

import io.github.gumitrio.backend.common.dto.PageResponse;
import io.github.gumitrio.backend.item.dto.ItemResponse;
import io.github.gumitrio.backend.item.dto.ItemSummaryResponse;
import io.github.gumitrio.backend.item.service.ItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
