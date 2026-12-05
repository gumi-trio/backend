package io.github.gumitrio.backend.auth.dto;

import io.github.gumitrio.backend.member.domain.Address;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest (

    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(min = 8, max = 64) String password,
    @NotBlank @Size(max = 100) String name,
    @Size(max = 100) String city,
    @Size(max = 100) String street,
    @Size(max = 10) String zipcode
    ){

    @AssertTrue(message = "주소(city, street, zipcode)는 모두 입력하거나 모두 비워야 합니다")
    public boolean isAddressAllOrNone(){ // 주소는 선택 입력: 세 필드가 모두 있거나 모두 비어 있으면(null 또는 빈 문자열) 통과, 일부만 있으면 400, 회원가입시에는 주소지가 필요 없음
        if(hasText(city) && hasText(street) && hasText(zipcode)){ // city, street, zipcode가 null이 아니고 값이 안 비워져 있을 때
            return true;
        }
        // 모두 비어 있을 때(null 또는 빈 문자열) 주소 없음으로 통과. 폼의 빈 입력칸은 ""로 오기 때문
        return !hasText(city) && !hasText(street) && !hasText(zipcode);
    }

    private boolean hasText(String value){
        return value != null && !value.isBlank(); // null을 먼저 검사해서 null이어도 NPE(NullPointerException) 없이 false
    }

    // 검증을 통과한 뒤 호출. 주소가 완전하면 Address, 비어 있으면(null 또는 빈 문자열) null → 빈 주소가 저장되지 않음
    public Address toAddress(){
        if(hasText(city) && hasText(street) && hasText(zipcode)){
            return new Address(city, street, zipcode);
        }
        return null;
    }
}
