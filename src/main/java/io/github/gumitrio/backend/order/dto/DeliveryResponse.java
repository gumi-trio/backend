package io.github.gumitrio.backend.order.dto;

import io.github.gumitrio.backend.order.domain.Delivery;
import io.github.gumitrio.backend.order.domain.DeliveryStatus;

public record DeliveryResponse(DeliveryStatus status, AddressDto address) {
    public static DeliveryResponse from(Delivery delivery) {
        return new DeliveryResponse(delivery.getStatus(), new AddressDto(delivery.getCity(), delivery.getStreet(), delivery.getZipcode()));
    }
}
