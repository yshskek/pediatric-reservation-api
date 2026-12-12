# 1단계: 소스를 빌드해 실행 파일(jar)을 만든다. 테스트는 CI에서 하므로 여기서는 하지 않는다.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.gradle ./gradlew bootJar --no-daemon

# 2단계: 실행에 필요한 JRE와 jar만 담는다.
FROM eclipse-temurin:21-jre
# GHCR이 이 이미지를 GitHub 저장소와 연결하는 데 쓴다.
LABEL org.opencontainers.image.source=https://github.com/yshskek/pediatric-reservation-api
WORKDIR /app
# 컨테이너 기본 시간대는 UTC라서, 예약 생성 시각이 한국 시간으로 남도록 바꾼다.
ENV TZ=Asia/Seoul
COPY --from=build /src/build/libs/*.jar app.jar
# root가 아닌 사용자로 실행한다.
USER 1000
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
