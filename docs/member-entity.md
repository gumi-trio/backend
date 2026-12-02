# 회원 엔티티 명세

2026-12-02 · 임덕윤 · 관련 문서: [db-spec.md](./db-spec.md) · [api-spec.md](./api-spec.md) · [usecase.md](./usecase.md)

회원 엔티티는 12/3 회원가입(UC-01)과 로그인(UC-02)이 바로 쓰므로 12/2에 먼저 만듭니다.

---

## 클래스 구조

```mermaid
classDiagram
    class Member {
        <<Entity>>
        -Long id
        -String email
        -String password
        -String name
        -Address address
        -Role role
        -LocalDateTime createdAt
        +create(email, encodedPassword, name, address)$ Member
    }
    class Address {
        <<Embeddable>>
        -String city
        -String street
        -String zipcode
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
    }
    Member *-- Address : 값 타입
    Member --> Role
    MemberRepository ..> Member
```

---

## 필드

| 필드 | 타입 | 컬럼 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| id | Long | member_id | PK, 자동 증가 | |
| email | String | email | NOT NULL, UNIQUE, 100자 | 로그인 ID |
| password | String | password | NOT NULL, 100자 | BCrypt로 암호화한 값만 저장 |
| name | String | name | NOT NULL, 50자 | |
| address | Address | city, street, zipcode | NOT NULL | 값 타입(`@Embedded`) |
| role | Role | role | NOT NULL | `USER`, `ADMIN` |
| createdAt | LocalDateTime | created_at | NOT NULL | 가입 일시 |

---

## 규칙

- 이메일은 중복될 수 없습니다. 가입 전에 `existsByEmail`로 확인하고, DB 유니크 제약으로 한 번 더 막습니다.
- 회원가입으로 만드는 회원의 권한은 항상 `USER`입니다. `ADMIN` 계정은 시드 데이터로만 넣습니다.
- 비밀번호는 서비스에서 BCrypt로 암호화한 뒤 엔티티에 넘깁니다. 엔티티는 평문 비밀번호를 받지 않습니다.
- setter를 두지 않고 정적 생성 메서드 `create`로만 만듭니다.
- 응답 DTO에 `password`를 넣지 않습니다.

---

## 코드

Spring Boot 4.2(Jakarta Persistence), Lombok 기준입니다.

```java
@Entity
@Table(name = "member")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false, length = 50)
    private String name;

    @Embedded
    private Address address;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static Member create(String email, String encodedPassword, String name, Address address) {
        Member member = new Member();
        member.email = email;
        member.password = encodedPassword;
        member.name = name;
        member.address = address;
        member.role = Role.USER;
        member.createdAt = LocalDateTime.now();
        return member;
    }
}
```

```java
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Address {

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false, length = 100)
    private String street;

    @Column(nullable = false, length = 10)
    private String zipcode;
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
}
```

---

## 쓰이는 곳

| 쓰는 곳 | 담당 | 쓰는 방식 |
| --- | --- | --- |
| 회원가입 (UC-01) | 차승우 | `existsByEmail`로 중복 확인 후 `Member.create`로 저장 |
| 로그인 (UC-02) | 차승우 | `findByEmail`로 조회해 비밀번호 대조, `id`와 `role`을 토큰에 담음 |
| 내 정보 조회 | 차승우 | 토큰의 회원 ID로 조회 |
| 장바구니 (UC-08, UC-09) | 임덕윤 | `cart_item.member_id`가 참조 |
| 주문 (UC-10) | 임덕윤 | `orders.member_id`가 참조, 배송지 생략 시 `address` 사용 |
| 상품 후기·댓글 (UC-16, UC-17) | 임덕윤 | `review.member_id`, `review_comment.member_id`가 참조, 목록에 작성자 `name` 표시 |
| 토큰 재발급·로그아웃 (UC-03, UC-04) | 차승우 | `refresh_token.member_id`가 참조 |
