package io.github.gumitrio.backend.member.service;

import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.dto.AddressUpdateRequest;
import io.github.gumitrio.backend.member.dto.MemberResponse;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static io.github.gumitrio.backend.common.constants.ErrorCode.MEMBER_NOT_FOUND;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;

    @Transactional(readOnly = true) // 조회만 하므로 변경 감지 생략
    public MemberResponse getMe(Long memberId) {
        return MemberResponse.from(findMember(memberId));
    }

    @Transactional
    public void updateAddress(Long memberId, AddressUpdateRequest request) {
        // save를 다시 부르지 않음: 조회한 엔티티의 값을 바꾸면 트랜잭션이 끝날 때 변경 감지로 UPDATE
        findMember(memberId).changeAddress(request.toAddress());
    }

    // 토큰의 회원 ID가 가리키는 회원이 삭제됐거나 없는 ID면 404
    private Member findMember(Long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(MEMBER_NOT_FOUND));
    }
}
