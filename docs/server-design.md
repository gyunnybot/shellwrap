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

## 카드 계산 구조 (5일차 구현)

### 계산기 구조

각 카드는 독립된 계산기 클래스로 구현한다. 공통 인터페이스는 쓰지 않고, 각 계산기가 필요한 파라미터만 받는다.

```
StatisticsAnalysisProcessor
  ├── IntroCardCalculator      → IntroCard
  ├── Top5CardCalculator       → Top5Card
  ├── BusiestCardCalculator    → BusiestCard
  ├── TypoCardCalculator       → TypoCard
  ├── TypeCardCalculator       → TypeCard
  └── SequenceCardCalculator   → (6일차 구현)
```

### 계산 흐름

```
1. AnalysisQueueService.processQueue()
   └─ AnalysisProcessor.process(analysis)
      └─ StatisticsAnalysisProcessor
         ├─ 100줄 미만 검사 → insufficient_data
         ├─ commandCounts 계산 (여러 카드에서 재사용)
         ├─ 각 카드 계산기 호출
         └─ ResultData 생성
```

### 카드별 표시 조건

| 카드 | 조건 | 미충족 시 |
|------|------|-----------|
| 1. intro | 항상 표시 | - |
| 2. top5 | 항상 표시 | - |
| 3. busiest | timedLines >= 50 | null |
| 4. typo | typoCount >= 3, intended가 typo의 10배 이상 | null |
| 5. sequence | repeatCount >= 5 | null (6일차 구현) |
| 6. alias | CLI가 계산, 서버는 그대로 저장 | null |
| 7. type | 분류된 명령어 20% 이상 | null |

### 설계 결정

**공통 인터페이스를 두지 않는 이유:**
- 각 카드의 입력 파라미터가 다름 (commands, commandCounts, notInstalled 등)
- 반환 타입도 다름 (IntroCard, Top5Card 등)
- 강제로 맞추면 불필요한 wrapper가 필요

**commandCounts를 미리 계산하는 이유:**
- Top5, Typo, Type 세 카드가 같은 데이터를 사용
- O(n) 순회를 한 번만 수행

**오타 거리 계산 (Damerau-Levenshtein):**
- intended(원래 명령어) 길이 기준으로 허용 거리 결정
- 1~4글자: 거리 1까지 허용
- 5글자 이상: 거리 2까지 허용
- 필터 순서: 길이 차이 → 거리 계산 (비용이 큰 연산 뒤로)

**개발자 유형 비율 계산:**
- 분모: 분류된 명령어만 (기타 제외)
- 30% 이상이면 특정 유형, 미만이면 올라운더형
- categoryShares는 횟수 내림차순 정렬

---

## 미구현 (6일차 예정)

- 카드 5 (반복의 아이콘): SequenceCardCalculator
