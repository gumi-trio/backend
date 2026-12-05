package io.github.gumitrio.backend.auth.dto;

import io.github.gumitrio.backend.member.domain.Member;

// 엔티티를 그대로 내보내지 않기 위한 DTO
public record SignupResponse(
        Long memberId
) {
    public static SignupResponse from(Member member) {
        return new SignupResponse(member.getId());
    }
}
