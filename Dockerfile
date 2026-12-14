# ===== 1단계: 빌드 (JDK + Gradle로 실행용 jar 만들기) =====
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# 빌드 설정만 먼저 복사: 소스만 바뀌면 아래 의존성 다운로드 단계는 캐시를 재사용
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon > /dev/null

# 소스는 자주 바뀌므로 나중에 복사
COPY src src
# bootJar: 실행용 jar 하나만 생성(plain jar 없음) / 테스트는 DB가 필요해 PR 전에 로컬에서 실행
RUN ./gradlew bootJar -x test --no-daemon

# ===== 2단계: 실행 (JRE + jar만) =====
FROM eclipse-temurin:21-jre
# root가 아닌 사용자로 실행
RUN groupadd --system spring && useradd --system --gid spring --no-create-home spring
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar
USER spring

# 기본 프로필을 prod로: 빠뜨려도 local 프로필(ddl-auto update, 로컬 JWT 비밀키)로 뜨지 않게
ENV SPRING_PROFILES_ACTIVE=prod \
    TZ=Asia/Seoul \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

# 8080: API, 8081: actuator(health, prometheus). 실제 공개 여부는 compose에서 정함
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
