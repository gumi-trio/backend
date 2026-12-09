package io.github.gumitrio.backend.member.dto;

import io.github.gumitrio.backend.member.domain.Address;

public record AddressResponse(String city, String street, String zipcode) {
    public static AddressResponse from(Address address) {
        // address가 null이면 null 반환 (주소 없는 회원 → "address": null)
        // 검증은 입력(Request)에서 하고, 응답(Response)은 이미 검증된 데이터를 옮기기만 하기에 따로 처리 할 필요 없음
        if(address == null) return null;
        return new AddressResponse(address.getCity(), address.getStreet(), address.getZipcode());
    }
}