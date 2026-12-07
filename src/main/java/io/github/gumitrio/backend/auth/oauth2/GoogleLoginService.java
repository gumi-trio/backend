package io.github.gumitrio.backend.auth.oauth2;

import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.domain.Provider;
import io.github.gumitrio.backend.member.domain.Role;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class GoogleLoginService {

    private final MemberRepository memberRepository;
    private final OAuth2Properties oAuth2Properties;

    @Transactional
    public Member login(String sub, String email, boolean emailVerified, String name) {
        // 1. 인증되지 않은 이메일(또는 이메일 없음) → LOGIN_FAILED
        if (!emailVerified || email == null || email.isBlank()) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }

        // 2. 권한 결정: isAdmin(email)이면 ADMIN, 아니면 USER
        Role role = oAuth2Properties.isAdmin(email) ? Role.ADMIN : Role.USER;

        // 3. (GOOGLE, sub)로 기존 회원 찾기 → 있으면 changeRole 후 반환
        Optional<Member> existingMember = memberRepository.findByProviderAndProviderId(Provider.GOOGLE, sub);
        if (existingMember.isPresent()) {
            Member member = existingMember.get();
            member.changeRole(role);
            return member;
        }

        // 4. 같은 이메일 회원이 있으면 → DUPLICATE_EMAIL (자동 연결 안 함)
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        String memberName = (name == null || name.isBlank()) ? email : name;

        // 5. 새로 가입: createGoogle → saveAndFlush (동시 가입은 DataIntegrityViolationException → DUPLICATE_EMAIL)
        try {
            Member newMember = Member.createGoogle(email, sub, memberName, role);
            return memberRepository.saveAndFlush(newMember);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
    }
}