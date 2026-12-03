package io.github.gumitrio.backend.member.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "member",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_member_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_member_provider", columnNames = {"provider", "provider_id"})
        },
        check = @CheckConstraint(name = "chk_member_provider", constraint =
                "(provider = 'LOCAL' AND password IS NOT NULL AND provider_id IS NULL)"
                        + " OR (provider = 'GOOGLE' AND password IS NULL AND provider_id IS NOT NULL)"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long id;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(length = 100)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Provider provider;

    @Column(name = "provider_id", length = 255)
    private String providerId;

    @Column(nullable = false, length = 100)
    private String name;

    @Embedded
    private Address address;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static Member createLocal(String email, String encodedPassword, String name, Address address) {
        Member member = new Member();
        member.email = email;
        member.password = encodedPassword;
        member.provider = Provider.LOCAL;
        member.name = name;
        member.address = address;
        member.role = Role.USER;
        member.createdAt = LocalDateTime.now();
        return member;
    }

    public static Member createGoogle(String email, String providerId, String name, Role role) {
        Member member = new Member();
        member.email = email;
        member.provider = Provider.GOOGLE;
        member.providerId = providerId;
        member.name = name;
        member.role = role;
        member.createdAt = LocalDateTime.now();
        return member;
    }

    public void changeAddress(Address address) {
        this.address = address;
    }

    public void changeRole(Role role) {
        this.role = role;
    }
}
