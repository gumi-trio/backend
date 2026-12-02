```mermaid
gantt
    title 쇼핑몰 백엔드 팀 프로젝트 (12/2 ~ 12/8)
    dateFormat  YYYY-MM-DD
    axisFormat  %m/%d

    section 공통
    킥오프 및 역할 분담            :milestone, m1, 2026-12-02, 0d
    1차 통합 (인증 연동)            :common1, 2026-12-06, 1d
    최종 통합 테스트 및 버그 수정    :crit, common2, 2026-12-08, 1d
    최종 발표 및 마무리             :milestone, m2, 2026-12-08, 0d

    section 임덕윤 (API/DB/구현)
    API 명세 작성                  :a1, 2026-12-02, 1d
    DB 명세 및 ERD 설계             :a2, 2026-12-02, 1d
    상품 조회 API 구현 (우선)        :crit, a3, after a1 a2, 1d
    회원 및 장바구니 API 구현        :a4, after a3, 1d
    주문 및 결제(Mock) API 구현      :crit, a5, after a4, 1d
    예외 처리 및 API 리팩토링        :a6, after a5, 1d
    인가 적용에 맞춰 API 수정         :a7, 2026-12-07, 2d

    section 차승우 인증 (Authentication)
    Security 구조 설계              :b1, 2026-12-02, 1d
    회원가입 및 로그인               :b2, after b1, 1d
    JWT 발급 및 인증 필터            :b3, after b2, 1d
    토큰 재발급 (Refresh Token)      :b4, after b3, 1d
    로그아웃 및 인증 예외 처리        :b5, after b4, 1d
    인증 완료                       :milestone, m3, 2026-12-07, 0d

    section 차승우 인가 (Authorization)
    일반 유저(USER) 권한 API 적용     :crit, b6, 2026-12-07, 1d
    관리자(ADMIN) 권한 API 적용       :crit, b7, after b6, 1d

    section 황동현 (트래픽/대시보드)
    트래픽 전략 수립 및 명세 리뷰     :c1, 2026-12-02, 1d
    Redis 및 모니터링 환경 세팅       :c2, after c1, 1d
    상품 조회 캐싱 적용              :c3, after a3, 1d
    Rate Limiting 적용              :c4, after a4, 1d
    주문 API 부하 테스트             :c5, after a5, 1d
    대시보드 사이트 구현              :c6, after c2, 3d
    인가 적용 후 재부하 테스트         :c7, 2026-12-07, 2d
```
