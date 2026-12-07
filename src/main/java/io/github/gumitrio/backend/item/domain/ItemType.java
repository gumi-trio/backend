package io.github.gumitrio.backend.item.domain;

public enum ItemType {
    BOOK, ALBUM, MOVIE;

    public static ItemType of(Item item) {
        return switch (item) {
            case Book b -> BOOK;
            case Album a -> ALBUM;
            case Movie m -> MOVIE;
            default -> throw new IllegalArgumentException("알 수 없는 상품 종류입니다.");
        };
    }
}