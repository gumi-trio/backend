package io.github.gumitrio.backend.item.dto;

import io.github.gumitrio.backend.item.domain.Item;
import io.github.gumitrio.backend.item.domain.ItemType;

//재고를 제외하면 ItemSummary와 유사, 재고는 자주 바꾸기 때문에 넣어주지 않았다.
public record ItemSummaryCache(Long itemId,
                               ItemType type,
                               String name,
                               int price) {
    public static ItemSummaryCache from(Item item) {
        return new ItemSummaryCache(item.getId(), ItemType.of(item), item.getName(), item.getPrice());
    }
}
