package io.github.gumitrio.backend.member.dto;

import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.domain.Provider;
import io.github.gumitrio.backend.member.domain.Role;

public record MemberResponse(
        Long memberId, String email, String name,
        Provider provider, Role role, AddressResponse address) {
    public static MemberResponse from(Member member) {
        return new MemberResponse(member.getId(), member.getEmail(), member.getName(),
                                  member.getProvider(), member.getRole(), AddressResponse.from(member.getAddress()));
    }
}
