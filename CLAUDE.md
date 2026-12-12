# CLAUDE.md

이 저장소에서 일하는 Claude에게 주는 안내입니다. 작업 전에 끝까지 읽어 주세요.

## 프로젝트 목적

- 유승환(GitHub: yshskek)의 **산업기능요원(보충역) 백엔드 취업용 포트폴리오** 프로젝트입니다.
- 지금 포트폴리오에서 가장 약한 부분인 **Java와 Spring Boot 경험을 증명**하는 것이 목표입니다.
- 대표 프로젝트인 영유아 케어 앱 [BabySense](https://github.com/2skyy/BabySence)(Flutter, Supabase, FastAPI, AWS EC2)와 같은 영유아 분야로 이어지도록 소아과 진료 예약을 주제로 정했습니다.
- 핵심 질문: **정원이 1명 남은 진료 시간에 100명이 동시에 예약하면 어떻게 될까?** 동시성 제어는 신입 백엔드 면접에서 자주 나오는 주제라, 이 문제를 직접 재현하고 해결하는 과정이 이 프로젝트의 차별점입니다.

## 가장 중요한 원칙: 사용자가 이해하고 설명할 수 있어야 합니다

- 사용자는 이 코드로 **면접을 봅니다.** "이 코드 왜 이렇게 짰어요?"에 직접 답할 수 있어야 합니다.
- 큰 코드를 한 번에 몰아서 만들지 말고, 단계마다 **무엇을 왜 하는지** 설명하면서 진행해 주세요.
- 새 개념(락, 트랜잭션 격리 수준, 영속성 컨텍스트 등)이 나오면 짧게 설명하고, 면접에서 나올 만한 질문을 함께 알려 주세요.
- 사용자가 직접 해 볼 수 있는 부분은 직접 하도록 남겨 두세요.
- 사용자가 2023~2025년에 배운 기술(C, Unity, Oracle, MongoDB 등)은 기억이 흐릿하다고 했습니다. 실제로 쓰지 않은 기술을 README나 포트폴리오에 추가하지 마세요.

## 3주 계획과 현재 상태

| 주차 | 할 일 | 상태 |
| --- | --- | --- |
| 1주차 | Spring Boot + JPA 기본 예약 API, 도메인 규칙, 테스트, CI | **완료** (2026-12-11) |
| 2주차 | 동시 예약 문제를 테스트로 재현 → 해결, 방식별 비교 | **완료** (2026-12-12) |
| 3주차 | PostgreSQL, Docker, EC2 배포, GitHub Actions 자동 배포 | **완료** (2026-12-13) |

### 2주차 진행 방향

1. **먼저 문제를 재현합니다.** 정원 1명(또는 10명)인 진료 시간에 `ExecutorService`와 `CountDownLatch`로 100개의 예약 요청을 동시에 보내는 테스트를 만들고, 정원보다 많이 예약되는 것을 실패하는 테스트로 보여 줍니다. 이 테스트는 `@Transactional`을 붙이면 안 됩니다(각 요청이 별도 트랜잭션이어야 함). 테스트 데이터는 직접 정리해야 합니다.
2. **원인을 설명합니다.** `ReservationService.reserve()`가 TimeSlot을 일반 조회한 뒤 `reserveSeat()`로 남은 자리를 확인하고 증가시키는데, 두 요청이 같은 `reservedCount`를 동시에 읽으면 둘 다 통과합니다(갱신 손실).
3. **해결 방법을 비교합니다.** 최소한 비관적 락(`@Lock(PESSIMISTIC_WRITE)`)과 낙관적 락(`@Version` + 재시도)을 적용해 보고, 가능하면 원자적 UPDATE 쿼리(`set reserved_count = reserved_count + 1 where reserved_count < capacity`)도 비교합니다. 각 방식의 장단점과 언제 쓰는지를 README에 정리합니다.
4. 결과(성공 건수, 걸린 시간 등)를 README의 **트러블슈팅 기록**에 남깁니다.

## 코드 구조

```
src/main/java/com/yshskek/reservation/
├── domain/       Member, Clinic, TimeSlot, Reservation, ReservationStatus
├── repository/   Spring Data JPA 리포지토리
├── service/      MemberService, ClinicService, ReservationService
├── web/          컨트롤러, web/dto (record DTO)
└── exception/    ErrorCode, BusinessException, GlobalExceptionHandler
```

- 도메인 규칙은 **엔티티 안**에 둡니다. (예: `TimeSlot.reserveSeat()`, `Reservation.cancel()`)
- 서비스는 `@Transactional(readOnly = true)`를 기본으로 하고, 쓰기 메서드에만 `@Transactional`을 붙입니다.
- 서비스는 엔티티 대신 DTO를 돌려줍니다. `open-in-view`는 꺼져 있습니다.
- 에러는 `ErrorCode` enum에 추가하고 `BusinessException`으로 던집니다. 응답 형태는 `{ "code", "message" }`입니다.
- 목록 조회처럼 연관 엔티티를 함께 쓰는 곳은 fetch join으로 N+1을 막습니다.
- Lombok은 쓰지 않습니다.

## 빌드와 테스트

- Java 21, Spring Boot 3.4.1, Gradle 8.14.3
- Gradle Wrapper(8.14.3)가 있습니다. 로컬과 CI 모두 `./gradlew`를 씁니다.
- 테스트: `./gradlew test`
- Windows에서 clone할 때 "Filename too long"이 나면 `git config --global core.longpaths true`를 먼저 실행합니다.
- DB: 기본은 H2 인메모리(`MODE=PostgreSQL`)이고, `postgres` 프로필을 켜면 PostgreSQL 17을 씁니다(`docker compose up -d db`). 앱까지 함께 띄우려면 `docker compose up -d --build`를 씁니다. CI는 PostgreSQL로 테스트합니다.
- PostgreSQL로 테스트할 때는 `DB_URL`로 `reservation_test` DB를 지정합니다. 동시성 테스트가 모든 테이블을 비우므로 개발용 `reservation` DB로 돌리지 마세요.
- 현재 테스트 18개가 모두 통과합니다(TimeSlot 단위 4, 예약 서비스 통합 7, 동시성 4, MockMvc API 흐름 3).

## 배포

- `main`에 push하면 CI가 이미지를 GHCR에 올리고, EC2 서버가 2분마다 확인해 스스로 받아 갑니다(`deploy/`). 실패하는 코드를 `main`에 올리지 마세요.
- `compose.yaml`과 `deploy/`는 서버에 자동으로 반영되지 않습니다. 바꾸면 서버의 `~/app`에 직접 복사해야 합니다.
- 서버는 비용 때문에 필요할 때만 켭니다. 켤 때마다 주소가 바뀝니다. 로그인 기능이 없으니 8080 포트를 공개하지 마세요.

## 커밋 규칙

- 커밋 메시지는 **한국어**로, `feat:`, `fix:`, `test:`, `refactor:`, `docs:`, `chore:` 접두어를 씁니다.
- 제목 아래 본문에 **무엇을 왜 바꿨는지**를 자세히 적습니다. 사용자의 강점이 "기록을 남기는 습관"이라 포트폴리오와 자기소개서에서 이 점을 강조하고 있습니다.
- 커밋은 작게, 자주 나눕니다. GitHub 잔디가 채워지는 것도 이 프로젝트의 목적 중 하나입니다.

## 관련 링크

- 웹 포트폴리오(노션): https://aquamarine-antelope-e6e.notion.site/423e4424dec68167bb31c1a020dc90af
- GitHub 프로필: https://github.com/yshskek
- BabySense: https://github.com/2skyy/BabySence
