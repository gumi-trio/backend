package io.github.gumitrio.backend.member.controller;

import io.github.gumitrio.backend.common.security.LoginMember;
import io.github.gumitrio.backend.member.dto.AddressUpdateRequest;
import io.github.gumitrio.backend.member.dto.MemberResponse;
import io.github.gumitrio.backend.member.service.MemberService;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequiredArgsConstructor
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService memberService;

    @GetMapping("/me")
    public MemberResponse getMe(@LoginMember Long memberId) {
        return memberService.getMe(memberId);
    }

    @PatchMapping("/me")
    public ResponseEntity<Void> updateAddress(
            @LoginMember Long memberId,
            @Valid @RequestBody AddressUpdateRequest request) {
        memberService.updateAddress(memberId, request);
        return ResponseEntity.ok().build();
    }
}