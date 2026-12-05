package io.github.gumitrio.backend.item.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ItemUpdateRequest(@Size(max = 100) @Pattern(regexp = ".*\\S.*") String name,
                                @PositiveOrZero Integer price, @PositiveOrZero Integer stockQuantity,
                                @Size(max = 100) String author, @Size(max = 20) String isbn,
                                @Size(max = 100) String artist, @Size(max = 255) String etc,
                                @Size(max = 100) String director, @Size(max = 100) String actor) {
}
