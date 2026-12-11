package io.github.gumitrio.backend.member.dto;

import io.github.gumitrio.backend.member.domain.Address;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressUpdateRequest(
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String street,
        @NotBlank @Size(max = 10) String zipcode) {
    public Address toAddress() { return new Address(city, street, zipcode); }
}
