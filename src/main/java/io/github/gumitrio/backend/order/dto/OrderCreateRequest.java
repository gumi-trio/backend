package io.github.gumitrio.backend.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record OrderCreateRequest(@NotEmpty List<@Valid OrderItemRequest> items, @Valid AddressDto address) {
}
