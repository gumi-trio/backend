# 쇼핑몰 백엔드 API 명세

2026-12-02 · 임덕윤 · 인증·운영은 차승우 명세 반영 · 관련 문서: [usecase.md](./usecase.md) · [db-spec.md](./db-spec.md) · [member-entity.md](./member-entity.md) · [gantt-chart.md](./gantt-chart.md)

---

## 공통 규칙

| 항목 | 규칙 |
| --- | --- |
| Base URL | `/api` |
| 형식 | 요청·응답 모두 `application/json; charset=UTF-8` |
| 인증 | Access Token은 `Authorization: Bearer {accessToken}` 헤더, Refresh Token은 `refresh_token` 쿠키 ([인증](#인증) 참고) |
| 현재 회원 | 컨트롤러는 `@LoginMember Long memberId`로 받습니다. 요청 본문·파라미터로 회원 ID를 받지 않습니다 |
| 응답 | 엔티티를 그대로 돌려주지 않고 DTO만 돌려줍니다. API는 기능당 한 버전만 둡니다 |
| 날짜 | ISO-8601 문자열 (`2026-12-05T14:30:00`) |
| 금액 | 원 단위 정수 |
| 페이지 | `page`(0부터), `size`(기본 20, 최대 100) 쿼리 파라미터 |

### 요청 처리 순서

```mermaid
flowchart LR
    req(["요청"]) --> nginx["Nginx<br/>(운영)"]
    nginx --> auth["인증 필터<br/>Access Token 검증"]
    auth -->|"토큰 없음·위조·만료"| e401(["401"])
    auth --> rate["Rate Limiter<br/>IP 기준"]
    rate -->|"한도 초과"| e429(["429"])
    rate --> authz["인가<br/>URL별 역할 확인"]
    authz -->|"역할 부족"| e403(["403"])
    authz --> owner["본인 확인<br/>작성자·주문자 또는 ADMIN"]
    owner -->|"남의 자원"| e403
    owner --> ctrl["컨트롤러"]
```

공개 API(회원가입, 이메일·구글 로그인, 토큰 재발급, 로그아웃, 상품·후기·댓글 조회)는 토큰 없이 인증 필터를 통과합니다. 그 밖의 API는 토큰이 없거나 위조되면 `INVALID_TOKEN`, 만료되면 `TOKEN_EXPIRED`로 401을 돌려줍니다. 역할(USER/ADMIN)은 SecurityConfig의 URL 규칙으로, 본인 확인(작성자·주문자 또는 ADMIN)은 `@PreAuthorize`로 검사합니다. CORS도 SecurityConfig 한 곳에서만 설정합니다.

운영에서는 모든 요청이 Nginx를 거칩니다. Swagger는 Nginx Basic Auth로 관리자만 열 수 있고, Prometheus 수집용 `/actuator/prometheus`는 관리 포트 8081로 분리해 Docker 내부망에서만 닿습니다([운영·내부 경로](#운영내부-경로) 참고). 대시보드(UC-13)는 API가 아니라 Grafana로 봅니다.

12/8\~12/9 통합 전까지는 임시 SecurityConfig로 모든 요청을 허용하고, `@LoginMember`는 `X-Test-Member-Id` 헤더 값을 회원 ID로 넘깁니다. 통합 때 이 헤더 처리를 지우고, 이후 로컬 테스트용 토큰은 [`POST /api/dev/token`](#post-apidevtoken)으로 받습니다. 단계별 설정은 [usecase.md의 Security 설정 단계](./usecase.md#액터와-권한)를 참고하세요.

### 페이지 응답

목록 API는 모두 아래 형식으로 응답합니다.

```json
{
  "content": [],
  "page": 0,
  "size": 20,
  "totalElements": 135,
  "totalPages": 7
}
```

### 오류 응답

모든 오류는 아래 형식 하나(`ErrorResponse`)로 돌려줍니다. 인증·인가 오류는 Security의 `AuthenticationEntryPoint`와 `AccessDeniedHandler`가 같은 형식으로 씁니다. `@ControllerAdvice`의 공통 예외 처리는 Security 예외(`AuthenticationException`, `AccessDeniedException`)를 잡아 500으로 바꾸지 않고 그대로 던집니다.

```json
{
  "status": 409,
  "code": "NOT_ENOUGH_STOCK",
  "message": "재고가 부족합니다.",
  "timestamp": "2026-12-05T14:30:00"
}
```

| 상태 | code | 상황 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | 입력값 검증 실패 |
| 400 | `ADDRESS_REQUIRED` | 주문에서 배송지를 생략했는데 회원 주소도 없음 |
| 401 | `INVALID_TOKEN` | Access Token 없음·위조·형식 오류 |
| 401 | `TOKEN_EXPIRED` | Access Token 만료. 재발급 후 원래 요청을 재시도 |
| 401 | `INVALID_REFRESH_TOKEN` | Refresh Token 없음·만료·폐기. 다시 로그인 |
| 401 | `REFRESH_TOKEN_REUSED` | 이미 쓴 Refresh Token 재사용. 그 회원의 Refresh Token을 모두 폐기 |
| 401 | `LOGIN_FAILED` | 이메일 또는 비밀번호 불일치. 구글 로그인 실패는 리다이렉트 쿼리 `?error=LOGIN_FAILED` |
| 402 | `PAYMENT_FAILED` | Mock 결제 거절 (응답에 `orderId` 추가) |
| 403 | `ACCESS_DENIED` | 역할 부족, 다른 회원의 자원 접근 |
| 403 | `REVIEW_NOT_ALLOWED` | 주문하지 않은 상품에 후기 작성 |
| 404 | `ITEM_NOT_FOUND` | 없는 상품 |
| 404 | `ORDER_NOT_FOUND` | 없는 주문 |
| 404 | `REVIEW_NOT_FOUND` | 없는 후기 |
| 404 | `COMMENT_NOT_FOUND` | 없는 댓글 |
| 409 | `DUPLICATE_EMAIL` | 이미 가입된 이메일(가입 방식 무관). 구글 로그인에서는 리다이렉트 쿼리 `?error=DUPLICATE_EMAIL` |
| 409 | `NOT_ENOUGH_STOCK` | 재고 부족 |
| 409 | `ALREADY_CANCELED` | 이미 취소된 주문 |
| 409 | `DUPLICATE_REVIEW` | 같은 상품에 후기를 두 번 작성 |
| 429 | `TOO_MANY_REQUESTS` | 요청 한도 초과 |

---

## API 목록

| 메서드 | 경로 | 설명 | 권한 | 유스케이스 | 담당 · 구현일 |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/auth/signup` | 이메일 회원가입 | 공개 | UC-01 | 차승우 · 12/3 |
| POST | `/api/auth/login` | 이메일 로그인 | 공개 | UC-02 | 차승우 · 12/3–12/4 |
| GET | `/oauth2/authorization/google` | 구글 로그인 시작 (Spring 기본 제공) | 공개 | UC-02 | 차승우 · 12/5 |
| GET | `/login/oauth2/code/google` | 구글 로그인 콜백 (Spring 기본 제공) | 공개 | UC-02 | 차승우 · 12/5 |
| POST | `/api/auth/refresh` | 토큰 재발급 | 공개(쿠키 필요) | UC-03 | 차승우 · 12/5 |
| POST | `/api/auth/logout` | 로그아웃 | 공개(쿠키 필요) | UC-04 | 차승우 · 12/6 |
| GET | `/api/members/me` | 내 정보 조회 | USER | - | 차승우 · 12/6 |
| PATCH | `/api/members/me` | 주소 입력·수정 | USER | - | 차승우 · 12/6 |
| POST | `/api/dev/token` | 테스트용 토큰 발급 | local 프로필 전용 | - | 차승우 · 12/4 |
| GET | `/api/items` | 상품 목록 조회 | 공개 | UC-05 | 임덕윤 · 12/3 |
| GET | `/api/items/{itemId}` | 상품 상세 조회 | 공개 | UC-05 | 임덕윤 · 12/3 |
| POST | `/api/items` | 상품 등록 | ADMIN | UC-06 | 임덕윤 · 12/3 |
| PATCH | `/api/items/{itemId}` | 상품 수정 | ADMIN | UC-07 | 임덕윤 · 12/3 |
| POST | `/api/orders` | 주문 (결제 포함) | USER | UC-08, UC-09 | 임덕윤 · 12/4 |
| GET | `/api/orders` | 내 주문 목록 조회 | USER | UC-10 | 임덕윤 · 12/4 |
| GET | `/api/orders/{orderId}` | 주문 상세 조회 | USER(본인) · ADMIN | UC-10 | 임덕윤 · 12/4 |
| POST | `/api/orders/{orderId}/cancel` | 주문 취소 | USER(본인) · ADMIN | UC-11 | 황동현 · 12/5 |
| POST | `/api/items/{itemId}/reviews` | 상품 후기 작성 | USER(구매자) | UC-14 | 임덕윤 · 12/5 |
| GET | `/api/items/{itemId}/reviews` | 상품 후기 목록 조회 | 공개 | UC-14 | 임덕윤 · 12/5 |
| GET | `/api/reviews/{reviewId}` | 상품 후기 상세 조회 | 공개 | UC-14 | 임덕윤 · 12/5 |
| PATCH | `/api/reviews/{reviewId}` | 상품 후기 수정 | USER(작성자) | UC-14 | 임덕윤 · 12/5 |
| DELETE | `/api/reviews/{reviewId}` | 상품 후기 삭제 | USER(작성자) · ADMIN | UC-14 | 임덕윤 · 12/5 |
| POST | `/api/reviews/{reviewId}/comments` | 후기 댓글 작성 | USER | UC-15 | 임덕윤 · 12/6 |
| GET | `/api/reviews/{reviewId}/comments` | 후기 댓글 목록 조회 | 공개 | UC-15 | 임덕윤 · 12/6 |
| PATCH | `/api/comments/{commentId}` | 후기 댓글 수정 | USER(작성자) | UC-15 | 임덕윤 · 12/6 |
| DELETE | `/api/comments/{commentId}` | 후기 댓글 삭제 | USER(작성자) · ADMIN | UC-15 | 임덕윤 · 12/6 |
| GET | `/api/admin/orders` | 전체 주문 조회 | ADMIN | UC-12 | 임덕윤 · 12/5 |

---

## 인증

로그인은 **이메일·비밀번호**와 **구글(OAuth2/OIDC)** 두 가지입니다. 어느 쪽으로 로그인해도 같은 방식의 토큰 두 개를 받고, 이후 API는 Access Token 하나로 인증합니다.

| 토큰 | 전달 | 만료 | 내용 |
| --- | --- | --- | --- |
| Access Token | 응답 본문으로 받아 `Authorization: Bearer` 헤더로 보냄 | 30분 | JWT. `sub`(회원 ID), `role` |
| Refresh Token | `refresh_token` 쿠키. HttpOnly · Secure · SameSite=Strict · Path=`/api/auth` | 14일 | 무작위 문자열. DB에는 SHA-256 해시만 저장 |

- **토큰은 URL에 싣지 않습니다.** 구글 로그인은 리다이렉트로 끝나므로 Refresh Token 쿠키만 받고, 도착한 페이지가 `POST /api/auth/refresh`로 Access Token을 받아 갑니다.
- **Refresh Token은 한 번만 씁니다(rotation).** 재발급할 때마다 기존 토큰을 폐기하고 새 토큰을 줍니다. 이미 폐기된 토큰이 다시 오면 탈취로 보고 그 회원의 Refresh Token을 모두 폐기합니다.
- 클라이언트는 `401 TOKEN_EXPIRED`를 받으면 재발급한 뒤 원래 요청을 한 번 재시도합니다.
- **ADMIN 권한**: 설정값 `app.admin-emails`에 있는 이메일로 **구글** 로그인하면 ADMIN, 그 밖에는 USER입니다. 이메일 가입은 이메일 소유를 확인하지 않으므로 관리자 이메일로 가입해도 USER입니다. 권한은 구글 로그인할 때마다 설정값으로 다시 맞춥니다.
- **이메일 하나에 가입 방식 하나**: 이메일로 가입한 주소로 구글 로그인하면 `?error=DUPLICATE_EMAIL`로 돌려보내고, 구글로 가입한 주소로 이메일 가입하면 409 `DUPLICATE_EMAIL`을 돌려줍니다. 두 계정을 자동으로 연결하지 않습니다(남의 이메일로 먼저 가입해 두는 계정 탈취를 막기 위해).

### 로그인 흐름

```mermaid
sequenceDiagram
    participant B as 브라우저·Swagger
    participant A as API 서버
    participant G as 구글
    participant D as DB

    alt 이메일 로그인
        B->>A: POST /api/auth/login (email, password)
        A->>D: 회원 조회 (provider=LOCAL), BCrypt 대조
        A->>D: Refresh Token 해시 저장
        A-->>B: 200 accessToken + refresh_token 쿠키
    else 구글 로그인
        B->>A: GET /oauth2/authorization/google
        A-->>B: 302 구글 로그인 페이지
        B->>G: 로그인·동의
        G-->>B: 302 인가 코드
        B->>A: GET /login/oauth2/code/google (code, state)
        A->>G: 인가 코드로 토큰 교환
        G-->>A: id_token (sub, email, name)
        A->>D: (GOOGLE, sub)로 회원 조회, 없으면 가입
        A->>D: Refresh Token 해시 저장
        A-->>B: refresh_token 쿠키 + 302 (ADMIN은 Swagger, USER는 redirect-uri)
        B->>A: POST /api/auth/refresh (쿠키 자동 전송)
        A-->>B: 200 accessToken + 새 refresh_token 쿠키
    end
```

### 재발급·로그아웃 흐름

```mermaid
sequenceDiagram
    participant B as 브라우저·Swagger
    participant A as API 서버
    participant D as DB

    B->>A: API 요청 (Bearer accessToken)
    A-->>B: 401 TOKEN_EXPIRED
    B->>A: POST /api/auth/refresh (쿠키 자동 전송)
    A->>D: 해시 조회, 폐기·만료 확인
    A->>D: 기존 토큰 폐기, 새 토큰 저장
    A-->>B: 200 accessToken + 새 refresh_token 쿠키
    B->>A: 원래 요청 재시도

    B->>A: POST /api/auth/logout (쿠키 자동 전송)
    A->>D: 토큰 revoked = true
    A-->>B: 204 + refresh_token 쿠키 삭제 (Max-Age=0)
```

로그아웃해도 이미 발급된 Access Token은 최대 30분 뒤 만료될 때까지 쓸 수 있습니다. 즉시 막는 블랙리스트는 Redis 도입 때 추가합니다([확장성](./db-spec.md#확장성)).

### POST /api/auth/signup

이메일 회원가입. 가입한 회원의 권한은 항상 USER이고, 가입만 하며 로그인시키지는 않습니다. 주소는 생략할 수 있고(세 필드 모두 보내거나 모두 생략), 나중에 [`PATCH /api/members/me`](#patch-apimembersme)로 넣습니다.

요청

| 필드 | 타입 | 필수 | 규칙 |
| --- | --- | --- | --- |
| email | string | O | 이메일 형식, 255자 이하 |
| password | string | O | 8자 이상 64자 이하 |
| name | string | O | 100자 이하 |
| city | string | - | 100자 이하 |
| street | string | - | 100자 이하 |
| zipcode | string | - | 10자 이하 |

```json
{
  "email": "user@example.com",
  "password": "password1234",
  "name": "홍길동",
  "city": "서울",
  "street": "테헤란로 1",
  "zipcode": "06234"
}
```

응답 `201 Created`

```json
{ "memberId": 1 }
```

오류: 400 `INVALID_INPUT`, 409 `DUPLICATE_EMAIL` (이메일·구글 어느 쪽으로 가입했든)

### POST /api/auth/login

이메일 로그인. 구글로 가입한 회원은 비밀번호가 없으므로 이 API로 로그인할 수 없습니다.

요청

```json
{ "email": "user@example.com", "password": "password1234" }
```

응답 `200 OK` + `Set-Cookie`

```json
{ "accessToken": "eyJhbGciOi...", "expiresIn": 1800 }
```

```
Set-Cookie: refresh_token=...; Path=/api/auth; Max-Age=1209600; HttpOnly; Secure; SameSite=Strict
```

오류: 401 `LOGIN_FAILED` (이메일이 없거나, 비밀번호가 틀리거나, 구글 가입 회원이거나. 어느 경우인지 알리지 않음)

### GET /oauth2/authorization/google

구글 로그인 시작. Spring Security가 제공하므로 컨트롤러를 만들지 않습니다. 브라우저 주소창이나 링크로 이동해야 하며, Swagger나 `fetch`로 호출하지 않습니다.

응답 `302` 구글 로그인 페이지

### GET /login/oauth2/code/google

구글 콜백. Spring Security가 `code`·`state`를 검증하고 구글과 토큰을 교환한 뒤, 성공 핸들러가 아래를 처리합니다.

1. `email_verified`가 true인지 확인한다.
2. `(provider=GOOGLE, provider_id=sub)`로 회원을 찾는다. 없으면 구글 이름·이메일로 가입시킨다(주소 없음). 같은 이메일이 이메일 가입 회원으로 있으면 실패로 돌려보낸다.
3. 이메일이 `app.admin-emails`에 있으면 ADMIN, 아니면 USER로 권한을 맞춘다.
4. Refresh Token을 발급해 해시를 저장하고 쿠키로 내려준다.

응답 `302`

| 결과 | 이동할 곳 |
| --- | --- |
| ADMIN 로그인 | `/swagger-ui/index.html` |
| USER 로그인 | 설정값 `app.oauth2.redirect-uri` |
| 실패 | `{app.oauth2.redirect-uri}?error=LOGIN_FAILED` 또는 `?error=DUPLICATE_EMAIL` |

### POST /api/auth/refresh

Access Token 재발급과 Refresh Token 교체. Access Token 없이 `refresh_token` 쿠키만으로 호출합니다. 요청 본문은 없습니다.

```mermaid
flowchart TD
    start(["POST /api/auth/refresh"]) --> cookie{"refresh_token 쿠키 있음?"}
    cookie -->|"없음"| invalid["401 INVALID_REFRESH_TOKEN"]
    cookie -->|"있음"| found{"해시가 DB에 있음?"}
    found -->|"없음"| invalid
    found -->|"있음"| revoked{"이미 폐기됨?"}
    revoked -->|"예"| reuse["회원 토큰 전부 폐기 후 401 REFRESH_TOKEN_REUSED"]
    revoked -->|"아니오"| expired{"만료됨?"}
    expired -->|"예"| invalid
    expired -->|"아니오"| rotate["기존 토큰 폐기, 새 토큰 저장"]
    rotate --> issued(["200 Access Token + 새 쿠키"])
```

응답 `200 OK` + 새 `Set-Cookie`

```json
{ "accessToken": "eyJhbGciOi...", "expiresIn": 1800 }
```

오류: 401 `INVALID_REFRESH_TOKEN` (다시 로그인), 401 `REFRESH_TOKEN_REUSED` (모든 기기에서 다시 로그인)

### POST /api/auth/logout

`refresh_token` 쿠키의 토큰을 폐기(`revoked = true`)하고 쿠키를 `Max-Age=0`으로 덮어씁니다. Access Token이 만료된 상태에서도 로그아웃할 수 있도록 공개 API로 둡니다. 쿠키가 없거나 이미 폐기된 토큰이어도 같은 응답을 돌려줍니다.

응답 `204 No Content`

### POST /api/dev/token

테스트용 Access Token 발급. `local` 프로필에서만 빈을 등록하므로 다른 프로필에서는 경로 자체가 없습니다(404). 통합 뒤 로컬 API 테스트에 씁니다. 배포 환경에는 없으므로 부하 테스트(12/14\~12/15)의 토큰은 이메일 로그인으로 받습니다.

요청

```json
{ "memberId": 1, "role": "USER" }
```

응답 `200 OK`

```json
{ "accessToken": "eyJhbGciOi..." }
```

오류: 404 회원 없음

---

## 회원

### GET /api/members/me

응답 `200 OK`. 주소를 아직 넣지 않았으면 `address`는 `null`입니다.

```json
{
  "memberId": 1,
  "email": "user@example.com",
  "name": "홍길동",
  "provider": "GOOGLE",
  "role": "USER",
  "address": { "city": "서울", "street": "테헤란로 1", "zipcode": "06234" }
}
```

### PATCH /api/members/me

주소 입력·수정. 구글로 가입한 회원은 주소 없이 가입되므로 주문 전에 이 API로 넣습니다. 세 필드를 모두 보냅니다.

요청

```json
{ "city": "서울", "street": "테헤란로 1", "zipcode": "06234" }
```

응답 `200 OK` (본문 없음)

오류: 400 `INVALID_INPUT`

---

## 상품

상품 정보는 서버 메모리(Caffeine)에 캐시하고, 재고 수량(`stockQuantity`)은 매번 DB에서 읽어 응답에 붙입니다.

### GET /api/items

쿼리 파라미터: `page`, `size`

응답 `200 OK`

```json
{
  "content": [
    { "itemId": 1, "type": "BOOK", "name": "JPA 프로그래밍", "price": 38000, "stockQuantity": 97 }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 135,
  "totalPages": 7
}
```

### GET /api/items/{itemId}

응답 `200 OK`. 종류에 해당하지 않는 필드는 `null`입니다.

```json
{
  "itemId": 1,
  "type": "BOOK",
  "name": "JPA 프로그래밍",
  "price": 38000,
  "stockQuantity": 97,
  "author": "김영한",
  "isbn": "9788960777330",
  "artist": null,
  "etc": null,
  "director": null,
  "actor": null
}
```

오류: 404 `ITEM_NOT_FOUND`

### POST /api/items

요청

| 필드 | 타입 | 필수 | 규칙 |
| --- | --- | --- | --- |
| type | string | O | `BOOK`, `ALBUM`, `MOVIE` 중 하나 |
| name | string | O | 100자 이하 |
| price | number | O | 0 이상 |
| stockQuantity | number | O | 0 이상 |
| author, isbn | string | - | `BOOK`일 때 |
| artist, etc | string | - | `ALBUM`일 때 |
| director, actor | string | - | `MOVIE`일 때 |

```json
{
  "type": "BOOK",
  "name": "JPA 프로그래밍",
  "price": 38000,
  "stockQuantity": 100,
  "author": "김영한",
  "isbn": "9788960777330"
}
```

응답 `201 Created`

```json
{ "itemId": 1 }
```

오류: 400 `INVALID_INPUT`. 등록 후 상품 목록 캐시를 비웁니다.

### PATCH /api/items/{itemId}

보낸 필드만 변경합니다(변경 감지, `@DynamicUpdate`). `type`은 바꿀 수 없습니다. `stockQuantity`를 보내면 그 값으로 덮어쓰므로, 주문이 몰리는 중에는 재고를 고치지 않습니다.

요청

```json
{ "price": 35000, "stockQuantity": 150 }
```

응답 `200 OK` (본문 없음)

오류: 400 `INVALID_INPUT`, 404 `ITEM_NOT_FOUND`. 수정 후 해당 상품의 상세 캐시와 목록 캐시를 비웁니다.

---

## 주문·결제

```mermaid
sequenceDiagram
    participant C as 클라이언트
    participant A as API 서버
    participant D as DB
    participant P as Mock 결제

    C->>A: POST /api/orders (items, address)
    A->>D: 재고 확인·차감 (조건부 UPDATE, 상품 ID 순)
    alt 재고 부족
        A-->>C: 409 NOT_ENOUGH_STOCK (전체 롤백)
    else 재고 충분
        A->>D: 주문·주문상품·배송 생성
        A->>P: 결제 요청 (총액)
        alt 결제 승인
            P-->>A: 승인, 결제 ID
            A->>D: 주문 ORDER 저장, 결제 내역 저장
            A-->>C: 201 Created
        else 결제 거절
            P-->>A: 거절
            A->>D: 재고 복구, 주문 CANCEL 저장, 결제 실패 내역 저장
            A-->>C: 402 PAYMENT_FAILED (orderId 포함)
        end
    end
```

결제가 거절되면 예외로 롤백하지 않고 커밋합니다. CANCEL 주문과 결제 실패 내역을 남기기 위해서입니다. Mock 결제는 항상 승인합니다. 결제 거절 흐름은 테스트에서 거절하는 결제 모듈로 바꿔 끼워 확인합니다(`OrderPaymentFailureTest`).

### POST /api/orders

요청

| 필드 | 타입 | 필수 | 규칙 |
| --- | --- | --- | --- |
| items | object[] | O | `itemId`와 `count`(1 이상)의 목록. 1개 이상, 같은 상품은 한 번만 |
| address | object | - | 생략하면 회원 주소로 배송. 회원 주소도 없으면 400 `ADDRESS_REQUIRED` |

```json
{
  "items": [
    { "itemId": 1, "count": 2 },
    { "itemId": 2, "count": 1 }
  ],
  "address": { "city": "서울", "street": "테헤란로 1", "zipcode": "06234" }
}
```

응답 `201 Created`

```json
{
  "orderId": 100,
  "status": "ORDER",
  "totalPrice": 114000,
  "paymentId": 55
}
```

오류: 400 `INVALID_INPUT` (목록이 비었거나 수량 1 미만, 같은 상품 중복), 400 `ADDRESS_REQUIRED`, 402 `PAYMENT_FAILED`, 404 `ITEM_NOT_FOUND`, 409 `NOT_ENOUGH_STOCK`

결제가 거절되면 CANCEL 주문이 남으므로, 402 응답에는 그 주문을 찾을 수 있게 `orderId`를 함께 넣습니다.

```json
{
  "status": 402,
  "code": "PAYMENT_FAILED",
  "message": "결제가 거절되었습니다.",
  "timestamp": "2026-12-05T14:30:00",
  "orderId": 101
}
```

### GET /api/orders

본인 주문을 최신순으로 돌려줍니다.

쿼리 파라미터: `status`(`ORDER`, `CANCEL`, 선택), `page`, `size`

응답 `200 OK`

```json
{
  "content": [
    {
      "orderId": 100,
      "representativeItemName": "JPA 프로그래밍 외 1건",
      "totalPrice": 114000,
      "status": "ORDER",
      "orderDate": "2026-12-05T14:30:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### GET /api/orders/{orderId}

응답 `200 OK`

```json
{
  "orderId": 100,
  "status": "ORDER",
  "totalPrice": 114000,
  "orderDate": "2026-12-05T14:30:00",
  "orderItems": [
    { "itemId": 1, "name": "JPA 프로그래밍", "orderPrice": 38000, "count": 2 },
    { "itemId": 2, "name": "스프링 입문", "orderPrice": 38000, "count": 1 }
  ],
  "delivery": {
    "status": "READY",
    "address": { "city": "서울", "street": "테헤란로 1", "zipcode": "06234" }
  },
  "payment": { "paymentId": 55, "amount": 114000, "status": "APPROVED", "paidAt": "2026-12-05T14:30:01" }
}
```

오류: 403 `ACCESS_DENIED` (다른 회원의 주문), 404 `ORDER_NOT_FOUND`

### POST /api/orders/{orderId}/cancel

주문을 CANCEL로 바꾸고, 주문상품마다 재고를 복구하고, Mock 결제를 취소합니다. 회원은 본인 주문만, 관리자는 모든 주문을 취소할 수 있습니다. 같은 주문을 동시에 두 번 취소하면 한 요청만 성공하고 다른 요청은 409를 받으며, 재고는 한 번만 복구됩니다.

응답 `200 OK` (본문 없음)

오류: 403 `ACCESS_DENIED`, 404 `ORDER_NOT_FOUND`, 409 `ALREADY_CANCELED`

---

## 상품 후기

후기는 그 상품이 들어간 ORDER 상태 주문이 있는 회원만 쓸 수 있고, 한 회원은 상품마다 후기를 하나만 씁니다. 조회는 공개입니다. 후기를 지우면 달린 댓글도 함께 지워집니다.

### POST /api/items/{itemId}/reviews

요청

| 필드 | 타입 | 필수 | 규칙 |
| --- | --- | --- | --- |
| rating | number | O | 1 이상 5 이하 |
| content | string | O | 1000자 이하 |

```json
{ "rating": 5, "content": "설명이 친절해서 입문용으로 좋습니다." }
```

응답 `201 Created`

```json
{ "reviewId": 30 }
```

오류: 400 `INVALID_INPUT`, 403 `REVIEW_NOT_ALLOWED` (주문하지 않았거나 주문이 모두 취소됨), 404 `ITEM_NOT_FOUND`, 409 `DUPLICATE_REVIEW`

### GET /api/items/{itemId}/reviews

상품의 후기를 최신순으로 돌려줍니다. 쿼리 파라미터: `page`, `size`

응답 `200 OK`

```json
{
  "content": [
    {
      "reviewId": 30,
      "memberName": "홍길동",
      "rating": 5,
      "content": "설명이 친절해서 입문용으로 좋습니다.",
      "commentCount": 2,
      "createdAt": "2026-12-06T10:00:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

오류: 404 `ITEM_NOT_FOUND`

### GET /api/reviews/{reviewId}

응답 `200 OK`

```json
{
  "reviewId": 30,
  "itemId": 1,
  "memberName": "홍길동",
  "rating": 5,
  "content": "설명이 친절해서 입문용으로 좋습니다.",
  "createdAt": "2026-12-06T10:00:00",
  "updatedAt": "2026-12-06T10:00:00"
}
```

오류: 404 `REVIEW_NOT_FOUND`

### PATCH /api/reviews/{reviewId}

보낸 필드만 변경합니다. 작성자만 수정할 수 있습니다.

```json
{ "rating": 4 }
```

응답 `200 OK` (본문 없음)

오류: 400 `INVALID_INPUT`, 403 `ACCESS_DENIED`, 404 `REVIEW_NOT_FOUND`

### DELETE /api/reviews/{reviewId}

작성자나 관리자가 삭제합니다. 달린 댓글도 함께 지웁니다.

응답 `204 No Content`

오류: 403 `ACCESS_DENIED`, 404 `REVIEW_NOT_FOUND`

### POST /api/reviews/{reviewId}/comments

회원과 관리자 누구나 쓸 수 있습니다. 구매 여부는 확인하지 않습니다.

요청

| 필드 | 타입 | 필수 | 규칙 |
| --- | --- | --- | --- |
| content | string | O | 500자 이하 |

```json
{ "content": "저도 이 책으로 시작했어요." }
```

응답 `201 Created`

```json
{ "commentId": 7 }
```

오류: 400 `INVALID_INPUT`, 404 `REVIEW_NOT_FOUND`

### GET /api/reviews/{reviewId}/comments

후기의 댓글을 작성순으로 돌려줍니다. 쿼리 파라미터: `page`, `size`

응답 `200 OK`

```json
{
  "content": [
    { "commentId": 7, "memberName": "김철수", "content": "저도 이 책으로 시작했어요.", "createdAt": "2026-12-07T09:00:00" }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

오류: 404 `REVIEW_NOT_FOUND`

### PATCH /api/comments/{commentId}

작성자만 수정할 수 있습니다.

```json
{ "content": "저도 이 책으로 시작했어요. 추천합니다." }
```

응답 `200 OK` (본문 없음)

오류: 400 `INVALID_INPUT`, 403 `ACCESS_DENIED`, 404 `COMMENT_NOT_FOUND`

### DELETE /api/comments/{commentId}

작성자나 관리자가 삭제합니다.

응답 `204 No Content`

오류: 403 `ACCESS_DENIED`, 404 `COMMENT_NOT_FOUND`

---

## 관리자

### GET /api/admin/orders

값이 있는 조건만 적용하는 동적 검색입니다. 조건이 없으면 전체 주문을 돌려줍니다.

쿼리 파라미터: `memberName`(선택), `status`(선택), `page`, `size`

응답 `200 OK`

```json
{
  "content": [
    { "orderId": 100, "memberName": "홍길동", "totalPrice": 114000, "status": "ORDER", "orderDate": "2026-12-05T14:30:00" }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

---

## 운영·내부 경로

| 경로 | 설명 | 접근 |
| --- | --- | --- |
| `/swagger-ui/**`, `/v3/api-docs/**` | API 문서 | 운영: Nginx Basic Auth(관리자만). 로컬: 열어 둠. API를 호출하려면 Swagger의 Authorize에 Access Token을 넣음 |
| `/actuator/health` | 헬스체크 | 공개 |
| `/actuator/prometheus` | 지표 수집 | 관리 포트 8081. 운영에서는 Docker 내부망의 Prometheus만 닿음 |

그 밖의 Actuator 경로는 열지 않습니다.

### 프록시 뒤에서 클라이언트 IP 알아내기

운영에서는 모든 요청이 Nginx를 거쳐 들어오므로, 아무 설정이 없으면 서버가 보는 요청 IP가 전부 Nginx 주소가 됩니다. 그러면 IP 기준 Rate Limiting이 모든 사용자를 한 명으로 세어, 전체 합계 1분 100회에서 막힙니다. 아래 세 가지로 실제 클라이언트 IP를 씁니다(차승우, 12/10\~12/13 배포 때 적용).

| 위치 | 설정 | 이유 |
| --- | --- | --- |
| Nginx | `proxy_set_header X-Forwarded-For $remote_addr;`, `X-Forwarded-Proto $scheme;`, `Host $host;` | 실제 클라이언트 IP와 https 여부를 서버에 전달. 클라이언트가 보낸 `X-Forwarded-For`는 이어 붙이지 않고 덮어써서 IP 위조를 막음 |
| Spring (운영 프로필) | `server.forward-headers-strategy: native` | `request.getRemoteAddr()`가 Nginx 주소 대신 실제 클라이언트 IP를 돌려줌. Rate Limiting 필터는 코드 변경 없이 이 값을 그대로 씀. 구글 로그인의 리디렉션 URI도 https 주소로 올바르게 만들어짐 |
| Docker | 서버 컨테이너의 8080 포트를 외부에 열지 않고 Nginx만 80·443을 엶 | Nginx를 건너뛰고 헤더를 위조해 직접 들어오는 길을 막음 |

로컬은 Nginx가 없으므로 이 설정 없이 그대로 동작합니다.

### Swagger로 테스트하는 순서

관리자가 Swagger로 테스트하는 순서는 다음과 같습니다.

1. 브라우저에서 `/oauth2/authorization/google`로 구글 로그인한다(관리자 이메일). Swagger로 돌아온다.
2. Swagger에서 `POST /api/auth/refresh`를 실행해 Access Token을 받는다(쿠키는 자동 전송).
3. Authorize에 Access Token을 넣고 API를 호출한다. 30분 뒤 401 `TOKEN_EXPIRED`가 나면 2번을 다시 한다.
