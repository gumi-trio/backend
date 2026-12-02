# 쇼핑몰 백엔드 DB 명세

2026-12-02 · 임덕윤 · 관련 문서: [usecase.md](./usecase.md) · [api-spec.md](./api-spec.md) · [member-entity.md](./member-entity.md)

---

## ERD

테이블은 7개입니다. jpashop의 회원·상품·주문·주문상품·배송 구조에 장바구니 항목과 결제를 더했습니다.

```mermaid
erDiagram
    MEMBER ||--o{ CART_ITEM : "담는다"
    MEMBER ||--o{ ORDERS : "주문한다"
    ITEM ||--o{ CART_ITEM : "담긴다"
    ITEM ||--o{ ORDER_ITEM : "주문된다"
    ORDERS ||--|{ ORDER_ITEM : "포함한다"
    ORDERS ||--|| DELIVERY : "배송한다"
    ORDERS ||--|| PAYMENT : "결제한다"

    MEMBER {
        bigint member_id PK
        varchar email UK
        varchar password
        varchar name
        varchar city
        varchar street
        varchar zipcode
        varchar role
        datetime created_at
    }
    ITEM {
        bigint item_id PK
        varchar dtype
        varchar name
        int price
        int stock_quantity
        varchar author
        varchar isbn
        varchar artist
        varchar etc
        varchar director
        varchar actor
        datetime created_at
        datetime updated_at
    }
    CART_ITEM {
        bigint cart_item_id PK
        bigint member_id FK
        bigint item_id FK
        int quantity
        datetime created_at
    }
    ORDERS {
        bigint order_id PK
        bigint member_id FK
        bigint delivery_id FK
        varchar status
        int total_price
        datetime order_date
    }
    ORDER_ITEM {
        bigint order_item_id PK
        bigint order_id FK
        bigint item_id FK
        int order_price
        int count
    }
    DELIVERY {
        bigint delivery_id PK
        varchar city
        varchar street
        varchar zipcode
        varchar status
    }
    PAYMENT {
        bigint payment_id PK
        bigint order_id FK
        int amount
        varchar status
        varchar transaction_id
        datetime paid_at
        datetime canceled_at
    }
```

---

## 공통 규칙

| 항목 | 규칙 |
| --- | --- |
| DBMS | MySQL 8, InnoDB, `utf8mb4` |
| 이름 | 테이블·컬럼 모두 snake_case |
| 기본 키 | `BIGINT AUTO_INCREMENT`, 이름은 `{테이블}_id` |
| enum | `VARCHAR`에 문자열로 저장 (`@Enumerated(EnumType.STRING)`) |
| 금액 | 원 단위 `INT` |
| 연관관계 | 모두 지연 로딩(`LAZY`) |

---

## 테이블

### member

| 컬럼 | 타입 | NULL | 키 | 설명 |
| --- | --- | --- | --- | --- |
| member_id | BIGINT | N | PK | |
| email | VARCHAR(100) | N | UK | 로그인 ID |
| password | VARCHAR(100) | N | | BCrypt 해시 |
| name | VARCHAR(50) | N | | |
| city | VARCHAR(100) | N | | 주소(Address 값 타입) |
| street | VARCHAR(100) | N | | 주소(Address 값 타입) |
| zipcode | VARCHAR(10) | N | | 주소(Address 값 타입) |
| role | VARCHAR(10) | N | | `USER`, `ADMIN` |
| created_at | DATETIME | N | | 가입 일시 |

- 유니크: `uk_member_email (email)`

### item

단일 테이블 상속입니다. `dtype`으로 종류를 구분하고, 종류에 해당하지 않는 컬럼은 NULL입니다.

| 컬럼 | 타입 | NULL | 키 | 설명 |
| --- | --- | --- | --- | --- |
| item_id | BIGINT | N | PK | |
| dtype | VARCHAR(10) | N | | `BOOK`, `ALBUM`, `MOVIE` |
| name | VARCHAR(100) | N | | |
| price | INT | N | | 0 이상 |
| stock_quantity | INT | N | | 0 이상 |
| author | VARCHAR(100) | Y | | BOOK |
| isbn | VARCHAR(20) | Y | | BOOK |
| artist | VARCHAR(100) | Y | | ALBUM |
| etc | VARCHAR(255) | Y | | ALBUM |
| director | VARCHAR(100) | Y | | MOVIE |
| actor | VARCHAR(100) | Y | | MOVIE |
| created_at | DATETIME | N | | |
| updated_at | DATETIME | N | | |

- 체크: `stock_quantity >= 0`

재고는 조건부 UPDATE로 차감해 동시에 주문해도 음수가 되지 않게 합니다. 변경된 행이 0이면 재고 부족으로 처리합니다.

```sql
UPDATE item
   SET stock_quantity = stock_quantity - :count
 WHERE item_id = :itemId
   AND stock_quantity >= :count;
```

### cart_item

회원의 장바구니는 그 회원의 `cart_item` 행 전체입니다. 같은 상품은 한 행에 수량으로 합칩니다.

| 컬럼 | 타입 | NULL | 키 | 설명 |
| --- | --- | --- | --- | --- |
| cart_item_id | BIGINT | N | PK | |
| member_id | BIGINT | N | FK | member |
| item_id | BIGINT | N | FK | item |
| quantity | INT | N | | 1 이상 |
| created_at | DATETIME | N | | |

- 유니크: `uk_cart_item_member_item (member_id, item_id)`

### orders

`order`가 SQL 예약어라 테이블 이름은 `orders`입니다.

| 컬럼 | 타입 | NULL | 키 | 설명 |
| --- | --- | --- | --- | --- |
| order_id | BIGINT | N | PK | |
| member_id | BIGINT | N | FK | member |
| delivery_id | BIGINT | N | FK, UK | delivery (1:1) |
| status | VARCHAR(10) | N | | `ORDER`, `CANCEL` |
| total_price | INT | N | | 주문상품 금액 합계 |
| order_date | DATETIME | N | | 주문 일시 |

- 인덱스: `idx_orders_member_date (member_id, order_date)` — 내 주문 최신순 조회
- 인덱스: `idx_orders_status (status)` — 전체 주문 상태 검색

### order_item

| 컬럼 | 타입 | NULL | 키 | 설명 |
| --- | --- | --- | --- | --- |
| order_item_id | BIGINT | N | PK | |
| order_id | BIGINT | N | FK | orders |
| item_id | BIGINT | N | FK | item |
| order_price | INT | N | | 주문 시점의 상품 가격 |
| count | INT | N | | 주문 수량 |

### delivery

| 컬럼 | 타입 | NULL | 키 | 설명 |
| --- | --- | --- | --- | --- |
| delivery_id | BIGINT | N | PK | |
| city | VARCHAR(100) | N | | 배송지 |
| street | VARCHAR(100) | N | | 배송지 |
| zipcode | VARCHAR(10) | N | | 배송지 |
| status | VARCHAR(10) | N | | `READY`, `COMP` |

### payment

| 컬럼 | 타입 | NULL | 키 | 설명 |
| --- | --- | --- | --- | --- |
| payment_id | BIGINT | N | PK | |
| order_id | BIGINT | N | FK, UK | orders (1:1) |
| amount | INT | N | | 결제 금액 |
| status | VARCHAR(10) | N | | `APPROVED`, `FAILED`, `CANCELED` |
| transaction_id | VARCHAR(50) | Y | | Mock 결제가 돌려준 결제 ID, 실패 시 NULL |
| paid_at | DATETIME | Y | | 승인 일시 |
| canceled_at | DATETIME | Y | | 취소 일시 |

---

## 상태 값

```mermaid
stateDiagram-v2
    direction LR
    state "주문 (orders.status)" as O {
        [*] --> ORDER : 결제 승인
        [*] --> CANCEL : 결제 거절
        ORDER --> CANCEL : 주문 취소
    }
    state "결제 (payment.status)" as P {
        [*] --> APPROVED : 결제 승인
        [*] --> FAILED : 결제 거절
        APPROVED --> CANCELED : 주문 취소
    }
    state "배송 (delivery.status)" as D {
        [*] --> READY : 주문 생성
        READY --> COMP : 배송 완료
    }
```

배송이 `COMP`인 주문은 취소할 수 없습니다.

---

## Redis

| 용도 | 키 | 값 | 만료 |
| --- | --- | --- | --- |
| Refresh Token | `refresh:{memberId}` | Refresh Token 문자열 | 14일 |
| 상품 상세 캐시 | `item:{itemId}` | 상품 정보 JSON (재고 제외) | 추후 확정 |
| 상품 목록 캐시 | `items:page:{page}:size:{size}` | 상품 정보 목록 JSON (재고 제외) | 추후 확정 |
| Rate Limiting | `rate:{memberId 또는 IP}` | 요청 횟수 | 한도 시간 창 |

- 상품을 등록하면 목록 캐시를, 수정하면 해당 상세 캐시와 목록 캐시를 지웁니다.
- 로그아웃하면 `refresh:{memberId}`를 지웁니다.

---

## 시드 데이터

| 대상 | 넣는 날 | 내용 |
| --- | --- | --- |
| 상품 | 12/3 | 부하 테스트에 쓸 상품 (도서·음반·영화) |
| ADMIN 계정 | 12/7 | 회원가입으로는 만들 수 없는 관리자 계정 |
| 테스트 회원 계정 | 12/7 | 재부하 테스트에 쓸 USER 계정 |
