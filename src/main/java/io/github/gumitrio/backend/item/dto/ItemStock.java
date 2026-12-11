package io.github.gumitrio.backend.item.dto;

// 목록 조회시 재고를 IN 쿼리로 한번에 가져올 때 사용
public record ItemStock(Long itemId, int stockQuantity) {
}
