package io.github.gumitrio.backend.item.dto;

import io.github.gumitrio.backend.item.domain.*;

//재고 수는 많은 변화를 갖기 때문에 제외하고 만들었다. -> 재고 수 제외하면 ItemResponse와 유사
public record ItemCache(Long itemId, ItemType type, String name, int price,
                        String author, String isbn, String artist, String etc,
                        String director, String actor) {
    public static ItemCache from(Item item) {
        return switch (item) {
            case Book b -> new ItemCache(b.getId(), ItemType.BOOK, b.getName(), b.getPrice(),
                    b.getAuthor(), b.getIsbn(), null, null, null, null);
            case Album a -> new ItemCache(a.getId(), ItemType.ALBUM, a.getName(), a.getPrice(),
                    null, null, a.getArtist(), a.getEtc(), null, null);
            case Movie m -> new ItemCache(m.getId(), ItemType.MOVIE, m.getName(), m.getPrice(),
                    null, null, null, null, m.getDirector(), m.getActor());
            default -> throw new IllegalArgumentException("알 수 없는 상품 종류입니다.");
        };
    }
}
