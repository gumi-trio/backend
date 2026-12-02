# 쇼핑몰 백엔드 API 명세

2026-12-02 · 임덕윤 · 관련 문서: [usecase.md](./usecase.md) · [db-spec.md](./db-spec.md) · [member-entity.md](./member-entity.md) · [gantt-chart.md](./gantt-chart.md)

---

## 공통 규칙

| 항목 | 규칙 |
| --- | --- |
| Base URL | `/api` |
| 형식 | 요청·응답 모두 `application/json; charset=UTF-8` |
| 인증 | `Authorization: Bearer {accessToken}` 헤더 |
| 날짜 | ISO-8601 문자열 (`2026-12-05T14:30:00`) |
| 금액 | 원 단위 정수 |
| 페이지 | `page`(0부터), `size`(기본 20, 최대 100) 쿼리 파라미터 |

### 요청 처리 순서

```mermaid
flowchart LR
    req(["요청"]) --> auth["인증 필터<br/>Access Token 검증"]
    auth -->|"토큰 위조·만료"| e401(["401"])
    auth --> rate["Rate Limiter<br/>회원 ID 또는 IP 기준"]
    rate -->|"한도 초과"| e429(["429"])
    rate --> authz["인가<br/>USER / ADMIN 확인"]
    authz -->|"권한 부족"| e403(["403"])
    authz --> ctrl["컨트롤러"]
```

공개 API는 토큰 없이 인증 필터를 통과합니다. 컨트롤러는 `@AuthenticationPrincipal`로 로그인한 회원 ID를 받습니다.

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
| 401 | `UNAUTHORIZED` | 토큰 없음 |
| 401 | `INVALID_TOKEN` | 토큰 위조·형식 오류 |
| 401 | `EXPIRED_TOKEN` | 토큰 만료 |
| 401 | `LOGIN_FAILED` | 이메일 또는 비밀번호 불일치 |
| 402 | `PAYMENT_FAILED` | Mock 결제 거절 |
| 403 | `FORBIDDEN` | 권한 부족, 다른 회원의 자원 접근 |
| 404 | `ITEM_NOT_FOUND` | 없는 상품 |
| 404 | `CART_ITEM_NOT_FOUND` | 없는 장바구니 항목 |
| 404 | `ORDER_NOT_FOUND` | 없는 주문 |
| 409 | `DUPLICATE_EMAIL` | 이미 가입된 이메일 |
| 409 | `NOT_ENOUGH_STOCK` | 재고 부족 |
| 409 | `ALREADY_CANCELED` | 이미 취소된 주문 |
| 409 | `ALREADY_DELIVERED` | 배송 완료된 주문 취소 |
| 429 | `TOO_MANY_REQUESTS` | 요청 한도 초과 |

---

## API 목록

| 메서드 | 경로 | 설명 | 권한 | 유스케이스 | 담당 · 구현일 |
| --- | --- | --- | --- | --- | --- |
| POST | `/api/auth/signup` | 회원가입 | 공개 | UC-01 | 차승우 · 12/3 |
| POST | `/api/auth/login` | 로그인 | 공개 | UC-02 | 차승우 · 12/3–12/4 |
| POST | `/api/auth/reissue` | 토큰 재발급 | 공개 | UC-03 | 차승우 · 12/5 |
| POST | `/api/auth/logout` | 로그아웃 | USER | UC-04 | 차승우 · 12/6 |
| GET | `/api/members/me` | 내 정보 조회 | USER | - | 임덕윤 · 12/4 |
| GET | `/api/items` | 상품 목록 조회 | 공개 | UC-05 | 임덕윤 · 12/3 |
| GET | `/api/items/{itemId}` | 상품 상세 조회 | 공개 | UC-05 | 임덕윤 · 12/3 |
| POST | `/api/items` | 상품 등록 | ADMIN | UC-06 | 임덕윤 · 12/3 |
| PATCH | `/api/items/{itemId}` | 상품 수정 | ADMIN | UC-07 | 임덕윤 · 12/3 |
| POST | `/api/cart/items` | 장바구니 담기 | USER | UC-08 | 임덕윤 · 12/4 |
| GET | `/api/cart` | 장바구니 조회 | USER | UC-09 | 임덕윤 · 12/4 |
| PATCH | `/api/cart/items/{cartItemId}` | 장바구니 수량 변경 | USER | UC-09 | 임덕윤 · 12/4 |
| DELETE | `/api/cart/items/{cartItemId}` | 장바구니 항목 삭제 | USER | UC-09 | 임덕윤 · 12/4 |
| POST | `/api/orders` | 주문 (결제 포함) | USER | UC-10, UC-11 | 임덕윤 · 12/5 |
| GET | `/api/orders` | 내 주문 목록 조회 | USER | UC-12 | 임덕윤 · 12/5 |
| GET | `/api/orders/{orderId}` | 주문 상세 조회 | USER(본인) · ADMIN | UC-12 | 임덕윤 · 12/5 |
| POST | `/api/orders/{orderId}/cancel` | 주문 취소 | USER(본인) · ADMIN | UC-13 | 임덕윤 · 12/5 |
| GET | `/api/admin/orders` | 전체 주문 조회 | ADMIN | UC-14 | 임덕윤 · 12/6 |
| GET | `/api/admin/dashboard/metrics` | 대시보드 지표 조회 | ADMIN | UC-15 | 황동현 · 12/7 |

---

## 인증

```mermaid
sequenceDiagram
    participant C as 클라이언트
    participant A as API 서버
    participant R as Redis
    participant D as DB

    C->>A: POST /api/auth/login (email, password)
    A->>D: 회원 조회, 비밀번호 대조
    A->>R: Refresh Token 저장
    A-->>C: accessToken, refreshToken

    C->>A: API 요청 (Bearer accessToken)
    A-->>C: 401 EXPIRED_TOKEN

    C->>A: POST /api/auth/reissue (refreshToken)
    A->>R: 저장된 Refresh Token과 비교
    A-->>C: 새 accessToken

    C->>A: POST /api/auth/logout
    A->>R: Refresh Token 삭제
    A-->>C: 200 OK
```

| 토큰 | 만료 | 담는 값 |
| --- | --- | --- |
| Access Token | 30분 | 회원 ID, 권한 |
| Refresh Token | 14일 | 회원 ID |

### POST /api/auth/signup

회원가입. 가입한 회원의 권한은 항상 USER입니다.

요청

| 필드 | 타입 | 필수 | 규칙 |
| --- | --- | --- | --- |
| email | string | O | 이메일 형식, 100자 이하 |
| password | string | O | 8자 이상 64자 이하 |
| name | string | O | 50자 이하 |
| city | string | O | 100자 이하 |
| street | string | O | 100자 이하 |
| zipcode | string | O | 10자 이하 |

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

오류: 400 `INVALID_INPUT`, 409 `DUPLICATE_EMAIL`

### POST /api/auth/login

요청

```json
{ "email": "user@example.com", "password": "password1234" }
```

응답 `200 OK`

```json
{
  "accessToken": "eyJhbGciOi...",
  "refreshToken": "eyJhbGciOi..."
}
```

오류: 401 `LOGIN_FAILED` (이메일과 비밀번호 중 어느 쪽이 틀렸는지 알리지 않음)

### POST /api/auth/reissue

Access Token 없이 Refresh Token만으로 호출합니다.

요청

```json
{ "refreshToken": "eyJhbGciOi..." }
```

응답 `200 OK`

```json
{ "accessToken": "eyJhbGciOi..." }
```

오류: 401 `INVALID_TOKEN`, 401 `EXPIRED_TOKEN` (다시 로그인 필요)

### POST /api/auth/logout

요청 본문 없음. 해당 회원의 Refresh Token을 삭제합니다.

응답 `200 OK` (본문 없음)

---

## 회원

### GET /api/members/me

응답 `200 OK`

```json
{
  "memberId": 1,
  "email": "user@example.com",
  "name": "홍길동",
  "address": { "city": "서울", "street": "테헤란로 1", "zipcode": "06234" },
  "role": "USER"
}
```

---

## 상품

상품 정보는 Redis에 캐시하고, 재고 수량(`stockQuantity`)은 매번 DB에서 읽어 응답에 붙입니다.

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

보낸 필드만 변경합니다(변경 감지). `type`은 바꿀 수 없습니다.

요청

```json
{ "price": 35000, "stockQuantity": 150 }
```

응답 `200 OK` (본문 없음)

오류: 400 `INVALID_INPUT`, 404 `ITEM_NOT_FOUND`. 수정 후 해당 상품의 상세 캐시와 목록 캐시를 비웁니다.

---

## 장바구니

장바구니는 본인 것만 읽고 바꿀 수 있습니다. 담을 때는 재고를 확인만 하고 차감하지 않습니다.

장바구니 응답 형식 (담기·조회·수량 변경 공통)

```json
{
  "items": [
    { "cartItemId": 10, "itemId": 1, "name": "JPA 프로그래밍", "price": 38000, "quantity": 2, "subtotal": 76000 }
  ],
  "totalPrice": 76000
}
```

### POST /api/cart/items

이미 담긴 상품이면 새 항목을 만들지 않고 수량을 더합니다.

요청

```json
{ "itemId": 1, "quantity": 2 }
```

응답 `200 OK` (장바구니 응답 형식)

오류: 400 `INVALID_INPUT` (수량 1 미만), 404 `ITEM_NOT_FOUND`, 409 `NOT_ENOUGH_STOCK` (합산 수량이 재고 초과)

### GET /api/cart

응답 `200 OK` (장바구니 응답 형식). 비어 있으면 `items`는 빈 배열, `totalPrice`는 0입니다.

### PATCH /api/cart/items/{cartItemId}

요청

```json
{ "quantity": 3 }
```

응답 `200 OK` (장바구니 응답 형식)

오류: 400 `INVALID_INPUT` (수량 1 미만), 403 `FORBIDDEN`, 404 `CART_ITEM_NOT_FOUND`, 409 `NOT_ENOUGH_STOCK`

### DELETE /api/cart/items/{cartItemId}

응답 `204 No Content`

오류: 403 `FORBIDDEN`, 404 `CART_ITEM_NOT_FOUND`

---

## 주문·결제

```mermaid
sequenceDiagram
    participant C as 클라이언트
    participant A as API 서버
    participant D as DB
    participant P as Mock 결제

    C->>A: POST /api/orders (cartItemIds, address)
    A->>D: 재고 확인·차감 (조건부 UPDATE)
    alt 재고 부족
        A-->>C: 409 NOT_ENOUGH_STOCK (전체 롤백)
    else 재고 충분
        A->>D: 주문·주문상품·배송 생성
        A->>P: 결제 요청 (총액)
        alt 결제 승인
            P-->>A: 승인, 결제 ID
            A->>D: 주문 ORDER 저장, 결제 내역 저장, 장바구니 항목 삭제
            A-->>C: 201 Created
        else 결제 거절
            P-->>A: 거절
            A->>D: 재고 복구, 주문 CANCEL 저장, 결제 실패 내역 저장
            A-->>C: 402 PAYMENT_FAILED
        end
    end
```

결제가 거절되면 예외로 롤백하지 않고 커밋합니다. CANCEL 주문과 결제 실패 내역을 남기기 위해서입니다.

### POST /api/orders

요청

| 필드 | 타입 | 필수 | 규칙 |
| --- | --- | --- | --- |
| cartItemIds | number[] | O | 본인 장바구니 항목 ID, 1개 이상 |
| address | object | - | 생략하면 회원 주소로 배송 |

```json
{
  "cartItemIds": [10, 11],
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

오류: 400 `INVALID_INPUT` (항목이 비었거나 본인 장바구니에 없는 항목), 402 `PAYMENT_FAILED`, 409 `NOT_ENOUGH_STOCK`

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

오류: 403 `FORBIDDEN` (다른 회원의 주문), 404 `ORDER_NOT_FOUND`

### POST /api/orders/{orderId}/cancel

주문을 CANCEL로 바꾸고, 주문상품마다 재고를 복구하고, Mock 결제를 취소합니다. 회원은 본인 주문만, 관리자는 모든 주문을 취소할 수 있습니다.

응답 `200 OK` (본문 없음)

오류: 403 `FORBIDDEN`, 404 `ORDER_NOT_FOUND`, 409 `ALREADY_CANCELED`, 409 `ALREADY_DELIVERED`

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

### GET /api/admin/dashboard/metrics

쿼리 파라미터: `from`, `to` (ISO-8601, 조회 기간)

응답 `200 OK`

```json
{
  "from": "2026-12-06T00:00:00",
  "to": "2026-12-07T00:00:00",
  "cacheHitRate": 0.87,
  "apis": [
    {
      "method": "POST",
      "path": "/api/orders",
      "requestCount": 12000,
      "p95Millis": 180,
      "errorRate": 0.012,
      "rateLimitedCount": 340
    }
  ]
}
```
