package io.github.gumitrio.backend.item.dto;

import io.github.gumitrio.backend.item.domain.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ItemCreateRequest(
        @NotNull ItemType type,
        @NotBlank @Size(max = 100) String name,
        @NotNull @PositiveOrZero Integer price,
        @NotNull @PositiveOrZero Integer stockQuantity,
        @Size(max = 100) String author,
        @Size(max = 20) String isbn,
        @Size(max = 100) String artist,
        @Size(max = 255) String etc,
        @Size(max = 100) String director,
        @Size(max = 100) String actor
) {
    public Item toEntity() {
        return switch (type) {
            case BOOK -> new Book(name, price, stockQuantity, author, isbn);
            case ALBUM -> new Album(name, price, stockQuantity, artist, etc);
            case MOVIE -> new Movie(name, price, stockQuantity, director, actor);
        };
    }
}
