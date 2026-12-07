package io.github.gumitrio.backend.item.dto;

import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.domain.ItemType;

public record ItemSummaryResponse(Long itemId, ItemType type, String name, int price, int stockQuantity) {
    public static ItemSummaryResponse from(Item item) {
        return new ItemSummaryResponse(item.getId(), ItemType.of(item), item.getName(), item.getPrice(), item.getStockQuantity());
    }
}
