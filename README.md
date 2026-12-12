# 소아과 진료 예약 API

보호자가 소아과 진료 시간을 예약하는 백엔드 API입니다.
영유아 케어 앱 [BabySense](https://github.com/2skyy/BabySence)를 만들며 겪은 "아이가 아플 때 소아과 예약이 어렵다"는 문제에서 출발했습니다.

이 프로젝트의 핵심 질문은 하나입니다.

> **정원이 1명 남은 진료 시간에 100명이 동시에 예약하면 어떻게 될까?**

1주차에는 기본 예약 기능을 만들고, 2주차에 이 동시성 문제를 테스트로 재현한 뒤 해결합니다.

![CI](https://github.com/yshskek/pediatric-reservation-api/actions/workflows/ci.yml/badge.svg)

## 기술 스택

- Java 21, Spring Boot 3.4, Spring Data JPA
- H2 (개발·테스트), PostgreSQL (배포 예정)
- JUnit 5, MockMvc
- GitHub Actions (CI)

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

## 진행 계획

- [x] **1주차** 기본 예약 API, 도메인 규칙, 단위·통합 테스트, CI
- [ ] **2주차** 동시 예약 문제 재현 테스트 → 락으로 해결, 방식별 비교
- [ ] **3주차** PostgreSQL, Docker, EC2 배포, 자동 배포

## 트러블슈팅 기록

진행하면서 만난 문제와 해결 과정을 여기에 남깁니다.

### 1. 정원 10명인 진료 시간에 80명 넘게 예약되는 문제

**문제**: 보호자 100명이 동시에 예약하는 테스트를 3번 돌리니 예약이 98건, 84건, 92건 생겼습니다. `reservedCount`는 10으로 남아서 이 값만 보면 정상처럼 보였습니다.

**원인**: 여러 트랜잭션이 같은 `reservedCount`를 읽고 모두 "자리 있음"으로 판단한 뒤, 서로의 값을 덮어썼습니다(갱신 손실). 취소도 같은 문제가 있어 10건을 동시에 취소해도 `reservedCount`가 8로 남았고, 같은 예약이 여러 번 취소됐습니다.

**해결**: 비관적 락(`@Lock(PESSIMISTIC_WRITE)`, SQL의 `select ... for update`)을 적용했습니다.

- 예약: `TimeSlot` 행을 잠근 뒤 중복 예약과 남은 자리를 확인합니다.
- 취소: `Reservation` 행을 잠가 중복 취소를 막고, `TimeSlot` 행을 잠근 뒤 자리를 돌려줍니다.

**결과**: 100명 중 정확히 10명만 성공하고 나머지 90명은 `SLOT_FULL`을 받습니다. 동시 중복 예약, 동시 취소, 같은 예약의 중복 취소도 테스트로 확인합니다.
