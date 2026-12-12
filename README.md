# 소아과 진료 예약 API

보호자가 소아과 진료 시간을 예약하는 백엔드 API입니다.
영유아 케어 앱 [BabySense](https://github.com/2skyy/BabySence)를 만들며 겪은 "아이가 아플 때 소아과 예약이 어렵다"는 문제에서 출발했습니다.

이 프로젝트의 핵심 질문은 하나입니다.

> **정원이 1명 남은 진료 시간에 100명이 동시에 예약하면 어떻게 될까?**

1주차에는 기본 예약 기능을 만들고, 2주차에 이 동시성 문제를 테스트로 재현한 뒤 해결합니다.

![CI](https://github.com/yshskek/pediatric-reservation-api/actions/workflows/ci.yml/badge.svg)

## 기술 스택

- Java 21, Spring Boot 3.4, Spring Data JPA
- H2 (간단한 로컬 실행), PostgreSQL 17 (CI 테스트, Docker Compose)
- JUnit 5, MockMvc
- Docker, GitHub Actions (CI/CD), GHCR, AWS EC2

## 도메인

```
Member(보호자) 1 ── N Reservation(예약) N ── 1 TimeSlot(진료 시간) N ── 1 Clinic(소아과)
```

| 엔티티 | 설명 |
| --- | --- |
| Member | 진료를 예약하는 보호자. 전화번호로 중복 가입을 막습니다. |
| Clinic | 소아과 병원 |
| TimeSlot | 병원의 진료 시간 한 칸. 정원(capacity)과 현재 예약 인원(reservedCount)을 가집니다. |
| Reservation | 보호자가 진료 시간을 예약한 기록. 확정(CONFIRMED) 또는 취소(CANCELED) 상태입니다. |

### 지키는 규칙
- 정원이 찬 진료 시간은 예약할 수 없습니다.
- 같은 보호자는 같은 진료 시간을 두 번 예약할 수 없습니다.
- 본인 예약만, 한 번만 취소할 수 있고, 취소하면 자리가 돌아옵니다.
- 한 병원에 같은 시각의 진료 시간은 하나만 열 수 있습니다.

## API

| 메서드 | 경로 | 설명 |
| --- | --- | --- |
| POST | `/api/members` | 보호자 가입 |
| GET | `/api/members/{memberId}/reservations` | 내 예약 목록 |
| POST | `/api/clinics` | 병원 등록 |
| POST | `/api/clinics/{clinicId}/slots` | 진료 시간 열기 |
| GET | `/api/clinics/{clinicId}/slots?date=2030-01-10` | 날짜별 진료 시간과 남은 자리 |
| POST | `/api/reservations` | 예약 |
| POST | `/api/reservations/{reservationId}/cancel` | 예약 취소 |

에러는 모두 같은 형태로 돌려줍니다.

```json
{ "code": "SLOT_FULL", "message": "남은 자리가 없습니다." }
```

## 실행

```bash
./gradlew bootRun   # http://localhost:8080
./gradlew test
```

기본은 H2 인메모리 DB라서 서버를 끄면 데이터가 사라집니다.

Docker가 있으면 Java 없이도 앱과 PostgreSQL을 함께 실행할 수 있습니다. 데이터는 볼륨에 남습니다.

```bash
docker compose up -d --build   # http://localhost:8080
docker compose stop            # 끄기
```

개발 중에는 DB만 Docker로 띄우고 앱은 Gradle로 실행합니다.

```bash
docker compose up -d db
./gradlew bootRun --args='--spring.profiles.active=postgres'
```

PostgreSQL에서 테스트할 때는 테스트 전용 DB를 씁니다. 동시성 테스트가 끝나면 모든 테이블을 비우기 때문에, 개발용 DB로 돌리면 데이터가 지워집니다.

```bash
docker compose exec db createdb -U reservation reservation_test   # 처음 한 번만
SPRING_PROFILES_ACTIVE=postgres DB_URL=jdbc:postgresql://localhost:5432/reservation_test ./gradlew test
```

## 배포 (AWS EC2)

EC2(t3.small, Ubuntu 24.04)에서 같은 `compose.yaml`로 앱과 PostgreSQL을 실행합니다.

- 아직 로그인 기능이 없어 API를 인터넷에 공개하지 않습니다. 보안 그룹은 SSH만, 관리자 IP에서만 허용합니다.
- 앱과 DB는 서버 안(`127.0.0.1`)에서만 접속을 받고, 외부에서는 SSH 터널로 접속합니다.
- 서버의 `.env`에 `DB_PASSWORD`와 `RESTART_POLICY=unless-stopped`를 둡니다. 이 파일은 저장소에 올리지 않습니다.
- 비용을 줄이려고 필요할 때만 서버를 켭니다. 서버를 켜면 앱과 DB가 자동으로 실행됩니다.

```bash
ssh -i <키 파일> -N -L 8081:localhost:8080 ubuntu@<서버 주소>   # http://localhost:8081
```

### 자동 배포

```
main에 push → 테스트(PostgreSQL) → 이미지 빌드 → 이미지가 켜지는지 확인 → GHCR에 올리기
EC2: 2분마다 GHCR 확인 → 새 이미지가 있으면 받아서 앱만 다시 실행
```

GitHub가 서버에 접속하는 대신 서버가 이미지를 받아 갑니다. SSH를 관리자 IP에만 열어 둔 채로 배포할 수 있고, 서버 키를 GitHub에 저장하지 않아도 됩니다. 서버가 꺼져 있을 때 push해도 다음에 켜면 최신 이미지를 받습니다.

서버에는 `compose.yaml`과 `deploy/`를 `~/app`에 두고 한 번만 설치합니다. 이 파일들을 바꾸면 서버에도 직접 복사해야 합니다.

```bash
sudo cp deploy/reservation-deploy.* /etc/systemd/system/
sudo systemctl enable --now reservation-deploy.timer
journalctl -u reservation-deploy   # 배포 기록
```

이전 버전으로 되돌리려면 서버에서 타이머를 멈춘 뒤(`sudo systemctl disable --now reservation-deploy.timer`), `compose.yaml`의 이미지 태그를 `latest` 대신 커밋 해시로 바꾸고 `docker compose up -d --no-build`를 실행합니다.

### 배포 확인

배포한 서버에서 정원 10명에 예약 요청 100개를 동시에 보내 10건만 성공하는 것과, 서버를 재부팅해도 예약이 남는 것을 확인했습니다. `main`에 push한 뒤 서버에 손대지 않아도 그 커밋의 이미지로 바뀌는 것도 이미지 해시를 비교해 확인했습니다.

## 진행 계획

- [x] **1주차** 기본 예약 API, 도메인 규칙, 단위·통합 테스트, CI
- [x] **2주차** 동시 예약 문제 재현 테스트 → 락으로 해결, 방식별 비교
- [x] **3주차** PostgreSQL, Docker, EC2 배포, 자동 배포

## 트러블슈팅 기록

진행하면서 만난 문제와 해결 과정을 여기에 남깁니다.

### 1. 정원 10명인 진료 시간에 80명 넘게 예약되는 문제

**문제**: 보호자 100명이 동시에 예약하는 테스트를 3번 돌리니 예약이 98건, 84건, 92건 생겼습니다. `reservedCount`는 10으로 남아서 이 값만 보면 정상처럼 보였습니다.

**원인**: 여러 트랜잭션이 같은 `reservedCount`를 읽고 모두 "자리 있음"으로 판단한 뒤, 서로의 값을 덮어썼습니다(갱신 손실). 취소도 같은 문제가 있어 10건을 동시에 취소해도 `reservedCount`가 8로 남았고, 같은 예약이 여러 번 취소됐습니다.

**해결**: 비관적 락(`@Lock(PESSIMISTIC_WRITE)`, SQL의 `select ... for update`)을 적용했습니다.

- 예약: `TimeSlot` 행을 잠근 뒤 중복 예약과 남은 자리를 확인합니다.
- 취소: `Reservation` 행을 잠가 중복 취소를 막고, `TimeSlot` 행을 잠근 뒤 자리를 돌려줍니다.

**결과**: 100명 중 정확히 10명만 성공하고 나머지 90명은 `SLOT_FULL`을 받습니다. 동시 중복 예약, 동시 취소, 같은 예약의 중복 취소도 테스트로 확인합니다.

### 2. 비관적 락, 낙관적 락, 원자적 UPDATE 비교

예약(`reserve()`)을 세 방식으로 바꿔 같은 조건에서 비교했습니다. 보호자 100명이 스레드 32개로 동시에 예약하고, 낙관적 락은 충돌하면 바로 재시도합니다.

| 방식 | 정원 10명 | 정원 100명 | 재시도 (정원 100명) |
| --- | --- | --- | --- |
| 비관적 락 (`select ... for update`) | 10.3~10.9ms | 13.4~13.6ms | 없음 |
| 낙관적 락 (`@Version` + 재시도) | 5.1~5.5ms | 22.4~26.5ms | 358~505번 |
| 원자적 UPDATE (`... where reserved_count < capacity`) | 5.0~6.3ms | 12.1~22.5ms | 없음 |

- 시간은 100명의 요청이 모두 끝날 때까지 걸린 시간입니다. 400번 예열한 뒤 50번 실행한 중앙값을 방식마다 3번 구해 범위로 적었습니다.
- H2 인메모리 DB를 로컬 PC에서 잰 값이라 실제 DB에서는 달라질 수 있습니다.
- 세 방식 모두 정원만큼만 예약됐습니다. 단, 낙관적 락에 재시도가 없으면 정원 100명에 100명이 예약해도 14~17명만 성공했습니다.

**알게 된 점**

- 자리가 금방 차는 상황(정원 10명)에서는 비관적 락이 가장 느렸습니다. 이미 마감된 진료 시간이어도 락을 얻을 때까지 기다린 뒤에야 거절되기 때문입니다.
- 모두 성공해야 하는 상황(정원 100명)에서는 낙관적 락이 충돌과 재시도를 반복해 비관적 락보다 느렸습니다.
- 원자적 UPDATE로 바꾸자 기존 서비스 테스트 7개 중 3개가 실패했습니다. UPDATE 쿼리는 DB만 바꾸고 영속성 컨텍스트의 `TimeSlot`은 예전 값으로 남기 때문입니다.
- 처음 측정에서는 예열이 부족해 낙관적 락이 약 53ms로 실제보다 느리게 나왔습니다. 예열과 반복을 늘려 다시 쟀습니다.

**선택**: 비관적 락을 유지합니다. 속도가 가장 빨라서가 아니라, 재시도 코드가 필요 없고 정원 규칙을 `TimeSlot.reserveSeat()` 한 곳에 둘 수 있기 때문입니다. 마감된 진료 시간에 요청이 몰려 락 대기가 문제가 되면 원자적 UPDATE를 먼저 검토합니다.

### 3. H2에서 통과한 락이 PostgreSQL에서도 동작하는지 확인

락은 DB마다 동작이 다를 수 있어, H2에서 통과한 테스트만으로는 배포할 DB에서도 안전하다고 할 수 없었습니다. PostgreSQL 17에서 전체 테스트 18개를 3번 돌려 모두 통과했습니다. 예약의 락을 일부러 빼면 정원 10명에 96건이 예약되어 테스트가 실패하는 것도 확인했습니다. CI도 PostgreSQL로 테스트합니다.

### 4. GHCR에 이미지를 올릴 때 마지막에 거절되는 문제

**문제**: 로그인과 레이어 업로드는 성공했는데, 이미지를 등록하는 마지막 단계에서 `denied`로 실패했습니다. 워크플로의 `packages: write` 권한은 이미 있었습니다.

**해결**: 이미지에 저장소 주소 라벨(`org.opencontainers.image.source`)을 붙이고, 빌드 부가 정보(attestation)를 빼서 이미지 하나만 올리게 바꾸자 성공했습니다. 두 가지를 함께 바꿔서 어느 쪽이 원인이었는지는 확인하지 못했습니다.

**알게 된 점**: 업로드 로그를 `tee`로 남기면 GitHub Actions의 기본 셸에서는 `docker push`가 실패해도 단계가 성공으로 처리될 수 있습니다. `shell: bash`를 명시해 `pipefail`을 켜서 막았습니다.
