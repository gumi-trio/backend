package io.github.gumitrio.backend.auth.service;

import io.github.gumitrio.backend.auth.dto.SignupRequest;
import io.github.gumitrio.backend.auth.dto.SignupResponse;
import io.github.gumitrio.backend.common.constants.ErrorCode;
import io.github.gumitrio.backend.common.exception.BusinessException;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public SignupResponse signup(SignupRequest request){
        // 이메일 중복 가입 방지
        if (memberRepository.existsByEmail(request.email())) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        String encodedPassword = passwordEncoder.encode(request.password());
        Member member = Member.createLocal(request.email(), encodedPassword, request.name(), request.toAddress()); // 규칙에 맞는 회원 객체를 메모리에 만듦

        try{
            // save는 INSERT를 트랜잭션 끝(커밋 시점)까지 미룰 수 있어서, 예외가 이 메서드의 try-catch 밖에서 발생. saveAndFlush는 그 자리에서 바로 INSERT해서 예외를 잡을 수 있다.
            memberRepository.saveAndFlush(member); // DB에 INSERT, 번호를 받아 객체에 채움
        }catch(DataIntegrityViolationException e){
            // existsByEmail 검사와 INSERT 사이에 같은 이메일이 먼저 가입된 경우 (동시 가입)
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }

        return SignupResponse.from(member); // 필요한 값(ID)만 응답 DTO로 변환
    }
}
