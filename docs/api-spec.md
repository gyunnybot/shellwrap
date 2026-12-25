# API 명세

CLI와 서버 간 통신 형식을 정의한 문서다.
3일차 CLI 개발과 4일차 서버 개발에서 이 문서를 따른다.

---

## 엔드포인트 목록

| 메서드 | 경로 | 설명 |
|--------|------|------|
| POST | `/api/upload` | 명령어 기록 업로드, 분석 시작 |
| GET | `/api/status/:id` | 분석 상태 조회 |
| GET | `/api/result/:id` | 분석 결과 조회 |
| DELETE | `/api/result/:id` | 결과 삭제 |

---

## POST /api/upload

명령어 기록을 업로드하고 분석을 시작한다.
링크는 즉시 반환되고, 분석은 백그라운드에서 진행된다.

### 요청

```http
POST /api/upload
Content-Type: application/json
```

```json
{
  "shell": "zsh",
  "timezone": "Asia/Seoul",
  "normalizerVersion": 1,
  "summary": {
    "totalLines": 1234,
    "skippedLines": 5,
    "timedLines": 1200,
    "maskedItems": 42,
    "maskedByRule": {
      "token-prefix": 10,
      "password-option": 8,
      "env-assignment": 15,
      "url-credential": 4,
      "high-entropy": 5
    }
  },
  "commands": [
    {
      "normalized": "git commit -m <ARG>",
      "timestamp": 1735000000
    }
  ]
}
```

요청 본문 형식은 `docs/upload-format.md` 참고.

### 응답

```http
HTTP/1.1 202 Accepted
Content-Type: application/json
```

```json
{
  "id": "a8f3k2",
  "url": "https://shellwrap.dev/r/a8f3k2",
  "status": "pending"
}
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `id` | string | 분석 ID (6자 영숫자) |
| `url` | string | 결과 페이지 URL |
| `status` | string | 초기 상태, 항상 `"pending"` |

### 에러

| 상태 코드 | 설명 |
|-----------|------|
| 400 | 잘못된 요청 형식 |
| 413 | 요청 본문이 너무 큼 (10MB 초과) |
| 429 | 요청 제한 초과 |

---

## GET /api/status/:id

분석 진행 상태를 조회한다.
CLI가 이 엔드포인트를 주기적으로 호출(폴링)하여 완료를 확인한다.

### 요청

```http
GET /api/status/a8f3k2
```

### 응답

```http
HTTP/1.1 200 OK
Content-Type: application/json
```

**분석 중:**
```json
{
  "id": "a8f3k2",
  "status": "pending",
  "progress": 45
}
```

**분석 완료:**
```json
{
  "id": "a8f3k2",
  "status": "completed",
  "progress": 100,
  "url": "https://shellwrap.dev/r/a8f3k2"
}
```

**분석 실패:**
```json
{
  "id": "a8f3k2",
  "status": "failed",
  "error": "Analysis timeout"
}
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `id` | string | 분석 ID |
| `status` | string | `"pending"` \| `"completed"` \| `"failed"` |
| `progress` | number | 진행률 (0-100) |
| `url` | string | 결과 URL (completed일 때만) |
| `error` | string | 에러 메시지 (failed일 때만) |

### 에러

| 상태 코드 | 설명 |
|-----------|------|
| 404 | ID를 찾을 수 없음 |

---

## GET /api/result/:id

분석 결과를 조회한다. 웹 프론트엔드가 호출한다.

### 요청

```http
GET /api/result/a8f3k2
```

### 응답

```http
HTTP/1.1 200 OK
Content-Type: application/json
```

```json
{
  "id": "a8f3k2",
  "createdAt": "2026-12-25T12:00:00Z",
  "expiresAt": "2027-01-01T12:00:00Z",
  "shell": "zsh",
  "timezone": "Asia/Seoul",
  "cards": {
    "intro": {
      "totalLines": 12480,
      "distinctCommands": 156,
      "firstDate": "2026-03-02",
      "lastDate": "2026-12-20",
      "activeDays": 294
    },
    "top5": [
      { "name": "git", "count": 3842, "ratio": 31 },
      { "name": "cd", "count": 1205, "ratio": 10 }
    ],
    "busiest": {
      "weekday": 2,
      "hour": 23,
      "heatmap": [[0, 5, 12], [3, 8, 15]]
    },
    "typo": {
      "typo": "gti",
      "intended": "git",
      "typoCount": 87,
      "intendedCount": 3842
    },
    "sequence": {
      "commands": ["git add <PATH>", "git commit -m <ARG>", "git push <ARG> <ARG>"],
      "repeatCount": 152
    },
    "alias": {
      "command": "docker compose -f <PATH> up -d",
      "count": 214,
      "length": 42,
      "suggestedAlias": "dcup"
    },
    "type": {
      "typeName": "Git 장인형",
      "category": "버전 관리",
      "ratio": 41,
      "categoryShares": {
        "버전 관리": 41,
        "JavaScript": 23,
        "기타": 36
      }
    }
  }
}
```

카드 필드 상세는 `docs/card.md` 참고.

### 에러

| 상태 코드 | 설명 |
|-----------|------|
| 404 | ID를 찾을 수 없음 (만료 포함) |

---

## DELETE /api/result/:id

결과를 즉시 삭제한다.

### 요청

```http
DELETE /api/result/a8f3k2
```

### 응답

```http
HTTP/1.1 204 No Content
```

### 에러

| 상태 코드 | 설명 |
|-----------|------|
| 404 | ID를 찾을 수 없음 |

---

## 공통 사항

### 요청 제한

- 본문 최대 크기: 10MB
- 분당 요청 제한: IP당 60회

### 데이터 보관

- 결과는 7일 후 자동 삭제
- `DELETE` 호출 시 즉시 삭제

### CLI 폴링 전략

1. 업로드 후 즉시 첫 상태 조회
2. `pending`이면 2초 간격으로 재조회
3. 최대 60초(30회) 폴링 후 타임아웃
4. `completed` 또는 `failed`면 폴링 중단

```
업로드 → 링크 출력 → 2초 대기 → 상태 조회 → ...
                      ↑__________________|
                      (pending이면 반복)
```

---

## 3일차 CLI 개발 가이드

서버가 아직 없으므로 가짜 서버(mock)로 테스트한다.

### 방법 1: --dry-run 옵션

```bash
shellwrap upload --dry-run
```

서버 호출 없이 요청 본문만 출력하고 종료.

### 방법 2: Mock 서버

간단한 Express 서버로 위 API를 흉내:

```javascript
app.post('/api/upload', (req, res) => {
  res.status(202).json({
    id: 'test123',
    url: 'http://localhost:3000/r/test123',
    status: 'pending'
  });
});

app.get('/api/status/:id', (req, res) => {
  // 3번째 호출부터 completed 반환
  res.json({ id: req.params.id, status: 'completed', progress: 100 });
});
```

4일차에 실제 서버를 만들 때 이 문서와 동일하게 구현하면 CLI 수정 없이 연결된다.
