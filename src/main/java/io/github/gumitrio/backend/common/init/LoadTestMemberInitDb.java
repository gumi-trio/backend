package io.github.gumitrio.backend.common.init;

import io.github.gumitrio.backend.member.domain.Address;
import io.github.gumitrio.backend.member.domain.Member;
import io.github.gumitrio.backend.member.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.parameters.P;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@Profile("local")
@RequiredArgsConstructor
public class LoadTestMemberInitDb implements ApplicationRunner{

    public static final int MEMBER_COUNT =1000;
    public static final String EMAIL_FORMAT = "loadtest%d@test.com";
    public static final String PASSWORD = "loadtest1234!";

    private final MemberRepository memberRepository;
    private PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if(memberRepository.existsByEmail(email(1)))  {
            logIdRange();
            return;
        }

        String encodedPassword = passwordEncoder.encode(PASSWORD);
        Address address = new Address("구미", "진평길 1", "00000");

        List<Member> members = new ArrayList<>(MEMBER_COUNT);
        for (int i = 1; i <= MEMBER_COUNT; i++) {
            members.add(Member.createLocal(email(i), encodedPassword, "부하테스트" + i, address));
        }
        memberRepository.saveAll(members);
        logIdRange();
    }

    private void logIdRange() {
        Long firstId = memberRepository.findByEmail(email(1)).orElseThrow().getId();
        Long lastId = memberRepository.findByEmail(email(MEMBER_COUNT)).orElseThrow().getId();
        log.info("부하 테스트 회원 {}명 준비됨: memberId {} ~ {}", MEMBER_COUNT, firstId, lastId);
    }

    private static String email(int n) {
        return String.format(EMAIL_FORMAT, n);
    }
}
