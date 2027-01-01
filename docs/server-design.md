# 서버 설계 문서

4일차 서버 개발에서 결정한 사항을 정리한다.

---

## 테이블 구조

### analysis 테이블

| 컬럼 | 타입 | 설명 |
|------|------|------|
| id | VARCHAR(20) | PK, 소문자+숫자 20자 |
| delete_token_hash | VARCHAR(64) | SHA-256 해시 (원문 저장 안 함) |
| status | VARCHAR(16) | PENDING, PROCESSING, COMPLETED, FAILED |
| attempts | INT | 처리 시도 횟수 |
| error_message | VARCHAR | 실패 시 사용자용 메시지 |
| shell | VARCHAR(8) | bash 또는 zsh |
| timezone | VARCHAR(64) | 사용자 시간대 |
| normalizer_version | INT | CLI 정규화 버전 |
| upload_data | JSON | 업로드된 명령어 데이터 |
| result_data | JSON | 분석 결과 (카드 데이터) |
| created_at | DATETIME(6) | 생성 시각 (UTC) |
| started_at | DATETIME(6) | 처리 시작 시각 |
| completed_at | DATETIME(6) | 처리 완료 시각 |
| expires_at | DATETIME(6) | 만료 시각 (7일 후) |

**인덱스:**
- `idx_status`: 대기열 조회용
- `idx_expires_at`: 만료 삭제용

---

## 상태 흐름

```
PENDING → PROCESSING → COMPLETED
    ↑         │
    └─────────┘ (실패 시, 3회 미만이면)
          │
          ↓ (3회 실패)
       FAILED
```

| 상태 | 설명 | API 노출 |
|------|------|----------|
| PENDING | 대기열에서 처리 대기 중 | "pending" |
| PROCESSING | 현재 처리 중 | "pending" (내부 상태 숨김) |
| COMPLETED | 분석 완료 | "completed" |
| FAILED | 3회 실패로 최종 실패 | "failed" |

---

## 대기열 방식

### 선택: DB 폴링 + 조건부 UPDATE

```java
@Scheduled(fixedDelayString = "${shellwrap.queue.poll-interval-ms:1000}")
public void processQueue() {
    // PENDING 상태 조회 → 조건부 UPDATE로 선점 → 처리
}

@Query("UPDATE Analysis a SET a.status = 'PROCESSING' ... WHERE a.id = :id AND a.status = 'PENDING'")
int claimForProcessing(String id, Instant now);
```

### 비교한 대안

| 방식 | 장점 | 단점 | 선택 이유 |
|------|------|------|-----------|
| **DB 폴링** | 단순, 추가 인프라 없음, 트랜잭션 보장 | 폴링 오버헤드 | ✓ 현재 규모에 적합 |
| Redis Queue | 빠른 폴링, 분산 처리 용이 | 추가 인프라, 복잡도 증가 | 과설계 |
| @Async | 코드 단순 | 서버 재시작 시 작업 유실, 부하 제어 어려움 | 신뢰성 부족 |

### 설정

```yaml
shellwrap:
  queue:
    poll-interval-ms: 1000    # 1초마다 폴링
    batch-size: 10            # 최대 10개 처리
    stale-minutes: 5          # 5분 이상 PROCESSING은 복구 대상
```

---

## 재시도와 복구

### 재시도

- 처리 실패 시 `attempts` 증가
- 3회 미만: PENDING으로 복귀 (다음 폴링에서 재처리)
- 3회 이상: FAILED로 확정

### 서버 재시작 복구

```java
@EventListener(ApplicationReadyEvent.class)
public void recoverStaleProcessing() {
    // 5분 이상 PROCESSING 상태 → PENDING으로 복구
}
```

---

## 업로드 데이터 보관

```yaml
shellwrap:
  retain-upload-data: true  # false면 분석 완료 후 upload_data 삭제
```

| 설정 | 용도 |
|------|------|
| true (기본) | 개발/디버깅, 재분석 가능 |
| false | 운영 환경, 저장 공간 절약 |

---

## ID와 삭제 토큰

### 분석 ID

- 형식: 소문자 + 숫자 20자 (`[a-z0-9]{20}`)
- 생성: `SecureRandom`으로 36진수 변환
- URL: `https://shellwrap.dev/r/{id}`

### 삭제 토큰

- 형식: `dt_` + 32바이트 base64url (약 43자)
- 저장: SHA-256 해시만 DB에 저장 (64자 hex)
- 검증: `MessageDigest.isEqual()`로 타이밍 공격 방지
- 로그: 토큰 원문은 절대 로그에 남기지 않음

---

## 요청 제한

### IP당 분당 60회

```yaml
shellwrap:
  ratelimit:
    requests-per-minute: 60
    cleanup-minutes: 10      # 미사용 버킷 정리
```

### IP 추출

현재: `request.getRemoteAddr()` 사용

```java
// ClientIpExtractor.java
// TODO: Nginx 뒤 배포 시 X-Forwarded-For 처리 추가
public static String extract(HttpServletRequest request) {
    return request.getRemoteAddr();
}
```

> **배포 시 주의:** 리버스 프록시 뒤에서는 `X-Forwarded-For` 헤더 처리 필요.
> 신뢰할 수 있는 프록시 IP 목록 설정과 IP 스푸핑 방지 로직 추가.

### 버킷 정리

- 10분 미사용 버킷 자동 삭제
- 1분 간격으로 정리 작업 실행

---

## 만료 삭제

```java
@Scheduled(fixedDelayString = "${shellwrap.cleanup.interval-ms:3600000}")
public void cleanupExpired() {
    repository.deleteExpired(Instant.now());
}
```

| 설정 | 값 |
|------|-----|
| 만료 기간 | 7일 |
| 삭제 주기 | 1시간 |
| 삭제 방식 | `@Modifying` 벌크 DELETE |

---

## 요청 크기 제한

- 최대 10MB
- `RequestSizeLimitFilter`에서 Content-Length 체크
- 초과 시 413 Payload Too Large

---

## 미구현 (5-6일차 예정)

- `GET /api/result/:id`: 분석 결과 조회 (웹 프론트엔드용)
- 실제 통계 계산 (현재는 PlaceholderAnalysisProcessor가 빈 카드 반환)
