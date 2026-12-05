package io.github.gumitrio.backend.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressDto(@NotBlank @Size(max = 100) String city, @NotBlank @Size(max = 100) String street,
                         @NotBlank @Size(max = 10) String zipcode) {
}
