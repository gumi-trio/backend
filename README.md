# 쇼핑몰 백엔드

## 문서

- [프로젝트 일정 및 간트 차트](./docs/gantt-chart.md)
- [유스케이스 명세서](./docs/usecase.md)
- [API 명세서](./docs/api-spec.md)
- [DB 명세서](./docs/db-spec.md)
- [회원 엔티티 명세서](./docs/member-entity.md)

## 로컬 실행

1. PostgreSQL을 띄웁니다. (`docker compose`가 안 되면 `docker-compose`)

   ```bash
   docker compose up -d
   ```

2. 앱을 실행합니다. 프로필을 지정하지 않으면 `local` 프로필로 뜹니다.

   ```bash
   ./gradlew bootRun
   ```

- DB 접속 정보: `localhost:5432`, DB·계정·비밀번호 모두 `shop`
- 바꾸려면 환경 변수 `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`를 설정합니다.
- DB를 내리려면 `docker compose down`, 데이터까지 지우려면 `docker compose down -v`
