import http from 'k6/http';
import {check, sleep} from 'k6';
import {Counter} from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const TOKEN_MODE = __ENV.TOKEN_MODE || 'local';   // local: dev token API / deploy: 회원가입 + 로그인
const VUS = Number(__ENV.VUS || 100);              // 동시 사용자 수
const DURATION = __ENV.DURATION || '3m';           // 측정 시간. Access Token이 30분이라 30분보다 짧아야 함
const MEMBER_ID_START = Number(__ENV.MEMBER_ID_START || 1); // local 모드: 시드 회원의 첫 ID

// LoadTestMemberInitDb의 상수와 같아야 함
const EMAIL_FORMAT = (n) => `loadtest${n}@test.com`;
const PASSWORD = 'loadtest1234!';

// 모든 요청에 공통으로 쓰는 JSON 헤더
const JSON_HEADERS = { 'Content-Type': 'application/json' };

const orderSuccess = new Counter('order_success');            // 성공한 주문 건수
const orderedQuantity = new Counter('order_success_quantity'); // 성공한 주문의 총 수량 (재고 비교용)
const rateLimited = new Counter('order_rate_limited');        // 429로 막힌 횟수 (Rate Limiting 켠 측정에서 확인)


export const options = {
    scenarios: {
        order: {
            executor: 'constant-vus', // 정해진 VU 수를 시간 내내 유지하는 방식
            vus: VUS,
            duration: DURATION,
        },
    },

    // setup()에서 토큰을 많이 받으면 기본 제한(60초)을 넘을 수 있어 넉넉히 늘림
    setupTimeout: '5m',
    teardownTimeout: '2m',

    // thresholds(통과 기준): 하나라도 어기면 k6가 실패로 끝남 (종료 코드 99)
    thresholds: {
        // {name:order}: 'order' 태그가 붙은 요청만 보겠다는 뜻.
        // 태그로 거르지 않으면 setup의 로그인(BCrypt라 느림) 시간까지 섞여 p95가 틀어진다.
        'http_req_duration{name:order}': ['p(95)<500'],

        // 주문 요청 중 실패(4xx·5xx) 비율이 1% 미만이어야 함.
        // Rate Limiting을 켠 측정에서는 429가 실패로 잡히므로 이 기준은 끈 측정에만 의미 있음
        'http_req_failed{name:order}': ['rate<0.01'],
        // 주문이 한 건이라도 성공해야 통과 (주문 0건인데 ✓로 보이는 것을 막음)
        'order_success': ['count>0'],
        // check(주문 성공 201) 성공률 99% 이상
        'checks': ['rate>0.99'],
    },
};

export function setup() {
    const setupParams = { headers: JSON_HEADERS, tags: { name: 'setup' } };

    // 4-1. 주문할 상품 ID 목록 가져오기
    // 상품 ID를 하드코딩하지 않고 목록 API로 받아 오므로 환경마다 ID가 달라도 된다
    const listRes = http.get(`${BASE_URL}/api/items?page=0&size=100`, { tags: { name: 'setup' } });
    if (listRes.status !== 200) {
        // setup에서 예외를 던지면 테스트 전체가 바로 중단된다 (잘못된 상태로 측정하지 않게)
        throw new Error(`상품 목록 조회 실패: ${listRes.status} ${listRes.body}`);
    }
    const itemIds = listRes.json('content').map((item) => item.itemId);
    if (itemIds.length === 0) {
        throw new Error('주문할 상품이 없습니다. 상품 시드(InitDb)를 확인하세요.');
    }

    // 4-2. 재고 확인용으로 시작 시점 재고 기록
    const initialStock = readStocks(itemIds);

    // 4-3. VU마다 쓸 Access Token 준비 (VU 1명 = 회원 1명)
    const tokens = [];
    for (let i = 0; i < VUS; i++) {
        tokens.push(TOKEN_MODE === 'deploy' ? tokenByLogin(i + 1, setupParams) : tokenByDevApi(MEMBER_ID_START + i, setupParams));
    }

    console.log(`준비 완료: 토큰 ${tokens.length}개, 상품 ${itemIds.length}개`);

    // 여기서 반환한 객체가 default()와 teardown()의 인자(data)로 전달된다
    return { tokens, itemIds, initialStock };
}

// local 모드: 비밀번호 없이 회원 ID로 바로 토큰 발급 (local 프로필 전용 API)
function tokenByDevApi(memberId, params) {
    const res = http.post(`${BASE_URL}/api/dev/token`,
        JSON.stringify({ memberId: memberId, role: 'USER' }), params);
    if (res.status !== 200) {
        throw new Error(`dev token 발급 실패 (memberId=${memberId}): ${res.status} ${res.body}`);
    }
    return res.json('accessToken');
}

// deploy 모드: 회원가입 → 로그인으로 토큰 받기
// 배포 환경에는 dev token API와 시드가 없으므로 이 방식을 쓴다.
// 한 IP에서 요청이 몰리므로 이 단계 동안은 서버의 Rate Limiting을 꺼 둬야 한다.
function tokenByLogin(n, params) {
    const email = EMAIL_FORMAT(n);

    // 이미 가입된 회원이면 실패(중복 이메일)하는데, 로그인만 되면 되므로 결과를 따지지 않는다
    http.post(`${BASE_URL}/api/auth/signup`, JSON.stringify({
        email: email,
        password: PASSWORD,
        name: `부하테스트${n}`,
        city: '서울', street: '테스트로 1', zipcode: '00000',
    }), params);

    const res = http.post(`${BASE_URL}/api/auth/login`,
        JSON.stringify({ email: email, password: PASSWORD }), params);
    if (res.status !== 200) {
        throw new Error(`로그인 실패 (${email}): ${res.status} ${res.body}`);
    }
    return res.json('accessToken');
}

// 상품마다 현재 재고를 { 상품ID: 재고 } 형태로 반환
// 조회에 실패하거나 재고가 숫자가 아니면 바로 중단한다 (틀린 값으로 재고를 비교하지 않게)
function readStocks(itemIds) {
    const stocks = {};
    for (const id of itemIds) {
        const res = http.get(`${BASE_URL}/api/items/${id}`, { tags: { name: 'setup' } });
        if (res.status !== 200) {
            throw new Error(`재고 조회 실패 (itemId=${id}): ${res.status} ${res.body}`);
        }
        const stock = res.json('stockQuantity');
        if (typeof stock !== 'number') {
            throw new Error(`재고 값이 숫자가 아님 (itemId=${id}): ${stock}`);
        }
        stocks[id] = stock;
    }
    return stocks;
}

// ─────────────────────────────────────────────────────────────
// 5. default(): 각 VU가 DURATION 동안 계속 반복하는 실제 측정 부분
// ─────────────────────────────────────────────────────────────
export default function (data) {
    // VU 번호로 토큰 선택. __VU는 1부터 시작하므로 1을 뺀다
    const token = data.tokens[(__VU - 1) % data.tokens.length];

    // 상품 하나를 무작위로 골라 1개 주문
    // (같은 상품에 몰리면 행 잠금 대기가 생기는데, 그것도 측정 대상이다)
    const itemId = data.itemIds[Math.floor(Math.random() * data.itemIds.length)];
    const count = 1;

    const body = JSON.stringify({
        items: [{ itemId: itemId, count: count }],
        address: { city: '서울', street: '테스트로 1', zipcode: '00000' },
    });

    const res = http.post(`${BASE_URL}/api/orders`, body, {
        headers: { ...JSON_HEADERS, Authorization: `Bearer ${token}` },
        tags: { name: 'order' }, // thresholds의 {name:order}와 연결되는 태그
    });

    // check: 조건이 맞았는지 기록만 하고 테스트를 멈추지는 않는다 (결과 요약에 성공률로 표시)
    const ok = check(res, {
        '주문 성공 (201)': (r) => r.status === 201,
    });

    if (ok) {
        orderSuccess.add(1);
        orderedQuantity.add(count);
    } else if (res.status === 429) {
        rateLimited.add(1);
    } else {
        // 예상하지 못한 실패는 원인을 볼 수 있게 출력 (너무 많으면 출력이 길어지니 처음에만 참고)
        console.warn(`주문 실패: ${res.status} ${res.body}`);
    }

    // think time: 실제 사용자는 쉬지 않고 연타하지 않으므로 잠깐 쉰다.
    // 0으로 하면 VU 100명이 쉬지 않고 요청해 실제보다 훨씬 강한 부하가 된다
    sleep(1);
}

// ─────────────────────────────────────────────────────────────
// 6. teardown(): 테스트가 끝난 뒤 한 번. 재고 정합성 확인 (재고 오차 0)
//    teardown에서는 위 Counter 값을 읽을 수 없으므로,
//    여기서는 "재고가 얼마나 줄었는지"를 출력하고
//    결과 요약의 order_success_quantity와 사람이 비교한다
// ─────────────────────────────────────────────────────────────
export function teardown(data) {
    const finalStock = readStocks(data.itemIds);

    let totalDecreased = 0;
    for (const id of data.itemIds) {
        const decreased = data.initialStock[id] - finalStock[id];
        if (finalStock[id] < 0) {
            console.error(`재고가 음수입니다! itemId=${id}, 재고=${finalStock[id]}`);
        }
        totalDecreased += decreased;
    }

    console.log('──────── 재고 정합성 확인 ────────');
    console.log(`줄어든 재고 합계: ${totalDecreased}`);
    console.log('→ 결과 요약의 order_success_quantity 값과 같으면 재고 오차 0');
}
