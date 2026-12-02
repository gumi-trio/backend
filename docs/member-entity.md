# 회원 엔티티 명세

2026-12-02 · 임덕윤 · 인증 필드는 차승우 명세 반영 · 관련 문서: [db-spec.md](./db-spec.md) · [api-spec.md](./api-spec.md) · [usecase.md](./usecase.md)

회원 엔티티는 12/3 이메일 회원가입(UC-01)과 로그인(UC-02)이 바로 쓰므로 12/2에 먼저 만듭니다. 구글 로그인(12/5)에 필요한 필드(`provider`, `providerId`)도 처음부터 넣어 둡니다.

---

## 클래스 구조

```mermaid
classDiagram
    class Member {
        <<Entity>>
        -Long id
        -String email
        -String password
        -Provider provider
        -String providerId
        -String name
        -Address address
        -Role role
        -LocalDateTime createdAt
        +createLocal(email, encodedPassword, name, address)$ Member
        +createGoogle(email, providerId, name, role)$ Member
        +changeAddress(address)
        +changeRole(role)
    }
    class Address {
        <<Embeddable>>
        -String city
        -String street
        -String zipcode
    }
    class Provider {
        <<enumeration>>
        LOCAL
        GOOGLE
    }
    class Role {
        <<enumeration>>
        USER
        ADMIN
    }
    class MemberRepository {
        <<interface>>
        +findByEmail(email) Optional~Member~
        +existsByEmail(email) boolean
        +findByProviderAndProviderId(provider, providerId) Optional~Member~
    }
    Member *-- Address : 값 타입
    Member --> Provider
    Member --> Role
    MemberRepository ..> Member
```

---

## 필드

| 필드 | 타입 | 컬럼 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| id | Long | member_id | PK, 자동 증가 | |
| email | String | email | NOT NULL, UNIQUE, 255자 | 이메일 가입은 로그인 ID, 구글 가입은 구글 계정 이메일 |
| password | String | password | 100자, NULL 허용 | BCrypt로 암호화한 값만 저장. 구글 가입은 NULL |
| provider | Provider | provider | NOT NULL | `LOCAL`, `GOOGLE` |
| providerId | String | provider_id | 255자, NULL 허용 | 구글 `sub`. `LOCAL`은 NULL |
| name | String | name | NOT NULL, 100자 | 중복 허용 |
| address | Address | city, street, zipcode | NULL 허용 | 값 타입(`@Embedded`). 로그인 후 입력 가능 |
| role | Role | role | NOT NULL | `USER`, `ADMIN` |
| createdAt | LocalDateTime | created_at | NOT NULL | 가입 일시 |

---

## 규칙

- 회원은 `id`로 식별합니다. 이름은 중복될 수 있으므로 이름으로 찾거나 중복 검사하지 않습니다.
- 이메일은 가입 방식과 상관없이 중복될 수 없습니다. 가입 전에 `existsByEmail`로 확인하고, DB 유니크 제약으로 한 번 더 막습니다. 이메일 가입 회원과 구글 가입 회원을 자동으로 연결하지 않습니다.
- 구글 회원은 이메일이 아니라 `(provider, providerId)`로 찾습니다. 구글 계정 이메일이 바뀌어도 같은 회원으로 로그인됩니다.
- 이메일 가입(`createLocal`)으로 만드는 회원의 권한은 항상 `USER`입니다. `ADMIN`은 설정값 `app.admin-emails`에 있는 이메일로 구글 로그인할 때 `createGoogle`·`changeRole`로 정합니다.
- 비밀번호는 서비스에서 BCrypt로 암호화한 뒤 엔티티에 넘깁니다. 엔티티는 평문 비밀번호를 받지 않습니다.
- setter를 두지 않고 정적 생성 메서드와 `changeAddress`, `changeRole`로만 값을 바꿉니다.
- 응답 DTO에 `password`, `providerId`를 넣지 않습니다.

---

## 코드

Spring Boot 4.2(Jakarta Persistence), Lombok 기준입니다.

```java
@Entity
@Table(name = "member",
        uniqueConstraints = @UniqueConstraint(name = "uk_member_provider", columnNames = {"provider", "provider_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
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
```

```java
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Address {

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String street;

    @Column(length = 10)
    private String zipcode;
}
```

```java
public enum Provider {
    LOCAL, GOOGLE
}
```

```java
public enum Role {
    USER, ADMIN
}
```

```java
public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Member> findByProviderAndProviderId(Provider provider, String providerId);
}
```

---

## 쓰이는 곳

| 쓰는 곳 | 담당 | 쓰는 방식 |
| --- | --- | --- |
| 이메일 회원가입 (UC-01) | 차승우 | `existsByEmail`로 중복 확인 후 `Member.createLocal`로 저장 |
| 이메일 로그인 (UC-02) | 차승우 | `findByEmail`로 조회해 `LOCAL`인지 확인하고 비밀번호 대조, `id`와 `role`을 토큰에 담음 |
| 구글 로그인 (UC-02) | 차승우 | `findByProviderAndProviderId(GOOGLE, sub)`로 조회, 없으면 `existsByEmail` 확인 후 `Member.createGoogle`로 저장. 있으면 `changeRole`로 관리자 여부 반영 |
| 내 정보 조회·주소 입력 | 차승우 | `@LoginMember`의 회원 ID로 조회, `changeAddress`로 주소 변경 |
| 주문 (UC-08) | 임덕윤 | `orders.member_id`가 참조, 배송지 생략 시 `address` 사용(없으면 400) |
| 상품 후기·댓글 (UC-14, UC-15) | 임덕윤 | `review.member_id`, `review_comment.member_id`가 참조, 목록에 작성자 `name` 표시 |
| 토큰 재발급·로그아웃 (UC-03, UC-04) | 차승우 | `refresh_token.member_id`가 참조 |
