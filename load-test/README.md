# 주문 API 부하 테스트 (k6)

[usecase.md 비기능 요구사항](../docs/usecase.md#비기능-요구사항)의 NFR-03·NFR-04를 측정하는 스크립트입니다.

| 목표 | 기준 |
| --- | --- |
| 동시 사용자 | 100명 |
| 주문 응답 시간 | p95 500ms 이하 |
| 재고 정합성 | 오차 0 (성공한 주문 수량 = 줄어든 재고) |

가상 사용자(VU)마다 회원 한 명의 토큰으로, 상품 하나를 무작위로 골라 1개씩 주문하기를 반복합니다(요청 사이 1초 대기).

## 준비

### k6 설치 (한 번만)

```powershell
winget install k6 --source winget
```

### 테스트 데이터

| 데이터 | 로컬 (`local` 프로필) | 배포 환경 |
| --- | --- | --- |
| 상품 | `InitDb`가 상품 30개를 넣음 (재고 각 100,000) | 미리 등록되어 있어야 함 |
| 회원 | `LoadTestMemberInitDb`가 `loadtest1@test.com` ~ `loadtest1000@test.com` 1000명을 넣음 | 스크립트 `setup()`이 회원가입 API로 만듦 |
| 토큰 | `POST /api/dev/token` (회원 ID로 발급) | `POST /api/auth/login` (이메일 로그인) |

- 스크립트는 상품 목록 첫 페이지(최대 100개)의 상품만 주문합니다.
- 회원 이메일 규칙과 비밀번호는 `LoadTestMemberInitDb`의 상수와 `order.js`의 `EMAIL_FORMAT`·`PASSWORD`가 같아야 합니다. 한쪽을 바꾸면 다른 쪽도 바꾸세요.

## 로컬에서 실행

### 1. DB와 서버 실행

```powershell
docker compose up -d
```

```powershell
$env:APP_RATE_LIMIT_ENABLED="false"; $env:SPRING_JPA_SHOW_SQL="false"; ./gradlew bootRun
```

- `APP_RATE_LIMIT_ENABLED=false`: 로컬에서는 모든 요청이 같은 IP라서, 끄지 않으면 IP당 1분 100회 한도에 바로 막힙니다.
- `SPRING_JPA_SHOW_SQL=false`: 쿼리 로그 출력이 응답 시간을 늘리므로 측정할 때는 끕니다.
- 서버 로그에서 `부하 테스트 회원 1000명 준비됨: memberId X ~ Y`를 확인합니다. **X**가 아래 `MEMBER_ID_START` 값입니다.
- 이 환경 변수는 현재 PowerShell 창에만 적용되며, 창을 닫으면 사라집니다.

### 2. 동작 확인 (VU 1명, 10초)

서버를 띄운 터미널은 그대로 두고, **다른 터미널**에서 실행합니다.

```powershell
k6 run -e TOKEN_MODE=local -e MEMBER_ID_START=1 -e VUS=1 -e DURATION=10s load-test/order.js
```

`주문 성공 (201)` 체크가 100%이면 본 측정으로 넘어갑니다.

### 3. 본 측정 (VU 100명, 3분)

```powershell
k6 run -e TOKEN_MODE=local -e MEMBER_ID_START=1 load-test/order.js
```

결과를 파일로 남기려면 `--summary-export`를 붙입니다(`results/`는 Git에 올리지 않습니다).

```powershell
k6 run -e TOKEN_MODE=local -e MEMBER_ID_START=1 --summary-export=load-test/results/local.json load-test/order.js
```

## 배포 환경에서 실행 (12/14~12/15)

```powershell
k6 run -e TOKEN_MODE=deploy -e BASE_URL=https://배포주소 load-test/order.js
```

- `setup()`이 회원가입과 로그인을 VU 수만큼 한 IP에서 보내므로, **준비 단계 동안 서버의 Rate Limiting을 꺼야 합니다.**
- 로그인(BCrypt) 시간은 `setup` 태그로 분리되어 주문 p95에 섞이지 않습니다.
- Access Token이 30분이므로 한 번 측정은 30분 안에 끝나야 합니다(기본 3분).
- 측정이 끝나면 배포 DB에 남은 테스트 회원(`loadtest*@test.com`)과 주문을 지웁니다.

## 환경 변수

`k6 run -e 이름=값`으로 넘깁니다.

| 이름 | 기본값 | 설명 |
| --- | --- | --- |
| `BASE_URL` | `http://localhost:8080` | 요청을 보낼 서버 주소 |
| `TOKEN_MODE` | `local` | `local`: dev token API / `deploy`: 회원가입 후 로그인 |
| `VUS` | `100` | 동시 사용자 수 (= 토큰 수) |
| `DURATION` | `3m` | 측정 시간 (30분 미만) |
| `MEMBER_ID_START` | `1` | `local` 모드: 시드 회원의 첫 ID. 서버 로그 값으로 바꿔 넣음 |

## 결과 보는 법

| 항목 | 의미 | 통과 기준 |
| --- | --- | --- |
| `http_req_duration{name:order}` | 주문 요청 응답 시간 | `p(95)<500` |
| `http_req_failed{name:order}` | 주문 요청 실패(4xx·5xx) 비율 | `rate<0.01` |
| `checks` | `주문 성공 (201)` 성공률 | `rate>0.99` |
| `order_success` | 성공한 주문 건수 | `count>0` (0건이면 측정이 안 된 것) |
| `order_success_quantity` | 성공한 주문의 총 수량 | 재고 비교에 사용 |
| `order_rate_limited` | 429로 막힌 횟수 | Rate Limiting을 켠 측정에서만 확인 |

- 기준을 하나라도 어기면 해당 줄에 ✗가 표시되고 k6가 종료 코드 99로 끝납니다. `setup()`에서 오류가 나면 종료 코드 107입니다.
- **재고 정합성:** 마지막에 출력되는 `줄어든 재고 합계`와 `order_success_quantity`가 같으면 재고 오차 0입니다. 측정 중 다른 주문이 들어오면 맞지 않으니, 다른 요청이 없는 상태에서 측정합니다.

### Rate Limiting을 켠 측정

서버를 `APP_RATE_LIMIT_ENABLED` 없이(기본값: 켬) 띄우고 같은 명령을 실행합니다. 한 PC에서 보내므로 한도를 넘는 요청이 429로 막히는지를 확인하는 측정입니다. 이때 `http_req_failed`·`checks` 기준이 ✗로 나오는 것은 예상된 결과입니다.

## 자주 나는 오류

| 증상 | 원인 | 해결 |
| --- | --- | --- |
| `dev token 발급 실패 (memberId=NaN)` | `MEMBER_ID_START`에 숫자가 아닌 값을 넣음 | 서버 로그의 첫 회원 ID(숫자)로 바꿔 넣기 |
| `dev token 발급 실패 ... MEMBER_NOT_FOUND` | 회원 ID 범위가 맞지 않음 | 서버 로그의 `memberId X ~ Y` 확인 |
| `상품 목록 조회 실패` / 연결 거부 | 서버가 꺼져 있거나 주소가 다름 | 서버 실행 여부와 `BASE_URL` 확인 |
| 주문이 대부분 429 | Rate Limiting이 켜져 있음 | `APP_RATE_LIMIT_ENABLED=false`로 서버 재시작 |
