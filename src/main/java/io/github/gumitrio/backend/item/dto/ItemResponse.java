package io.github.gumitrio.backend.item.dto;

import io.github.gumitrio.backend.item.domain.*;

public record ItemResponse(Long itemId, ItemType type, String name, int price, int stockQuantity, String author,
                           String isbn, String artist, String etc, String director, String actor) {
    public static ItemResponse from(Item item) {
        return switch (item) {
            case Book b ->
                    new ItemResponse(b.getId(), ItemType.BOOK, b.getName(), b.getPrice(), b.getStockQuantity(), b.getAuthor(), b.getIsbn(), null, null, null, null);
            case Album a ->
                    new ItemResponse(a.getId(), ItemType.ALBUM, a.getName(), a.getPrice(), a.getStockQuantity(), null, null, a.getArtist(), a.getEtc(), null, null);
            case Movie m ->
                    new ItemResponse(m.getId(), ItemType.MOVIE, m.getName(), m.getPrice(), m.getStockQuantity(), null, null, null, null, m.getDirector(), m.getActor());
            default -> throw new IllegalArgumentException("알 수 없는 상품 종류입니다.");
        };
    }

    public static ItemResponse of(ItemCache c, int stockQuantity) {
        return new ItemResponse(c.itemId(), c.type(), c.name(), c.price(), stockQuantity,
                c.author(), c.isbn(), c.artist(), c.etc(), c.director(), c.actor());
    }
}
