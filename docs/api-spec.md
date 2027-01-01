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
| DELETE | `/api/result/:id` | 결과 삭제 (인증 필요) |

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
  ],
  "notInstalledCommands": ["gti", "dokcer", "nmp"],
  "alias": {
    "command": "docker compose -f <PATH> up -d",
    "count": 214,
    "length": 42,
    "suggestedAlias": "dcup"
  }
}
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `notInstalledCommands` | `string[]` | 사용자 컴퓨터에 설치되지 않은 명령어 이름 목록 (CLI가 `command -v`로 확인). 오타 카드 판단에 사용 |
| `alias` | `object \| null` | 단축키 카드 후보. 후보가 없으면 `null`. 실제 단축키 설정 줄은 보내지 않음 |

요청 본문 형식 상세는 `docs/upload-format.md` 참고.

### 응답

```http
HTTP/1.1 202 Accepted
Content-Type: application/json
```

```json
{
  "id": "a8f3k2x9p1m7n4b6",
  "url": "https://shellwrap.dev/r/a8f3k2x9p1m7n4b6",
  "status": "pending",
  "deleteToken": "dt_7f3a9c2e1b4d8f6a"
}
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `id` | string | 분석 ID (16자 이상 무작위 영숫자) |
| `url` | string | 결과 페이지 URL |
| `status` | string | 초기 상태, 항상 `"pending"` |
| `deleteToken` | string | 삭제용 토큰. CLI가 로컬에 저장해 `shellwrap delete`에서 사용 |

### 에러

| 상태 코드 | 설명 |
|-----------|------|
| 400 | 잘못된 요청 형식 (필수 필드 누락, 잘못된 timezone 등) |
| 413 | 요청 본문이 너무 큼 (10MB 초과) |
| 422 | 데이터 부족 (100줄 미만) |
| 429 | 요청 제한 초과 |

**422 응답 예시:**
```json
{
  "error": "insufficient_data",
  "totalLines": 42
}
```

> **참고:** CLI가 업로드 전에 100줄 미만을 확인하고 업로드하지 않으므로, 정상 CLI에서는 422가 발생하지 않는다. 서버의 안전장치다.

---

## GET /api/status/:id

분석 진행 상태를 조회한다.
CLI가 이 엔드포인트를 주기적으로 호출(폴링)하여 완료를 확인한다.

### 요청

```http
GET /api/status/a8f3k2x9p1m7n4b6
```

### 응답

```http
HTTP/1.1 200 OK
Content-Type: application/json
```

**분석 중:**
```json
{
  "id": "a8f3k2x9p1m7n4b6",
  "status": "pending"
}
```

**분석 완료:**
```json
{
  "id": "a8f3k2x9p1m7n4b6",
  "status": "completed",
  "url": "https://shellwrap.dev/r/a8f3k2x9p1m7n4b6"
}
```

**분석 실패:**
```json
{
  "id": "a8f3k2x9p1m7n4b6",
  "status": "failed",
  "error": "Analysis timeout"
}
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `id` | string | 분석 ID |
| `status` | string | `"pending"` \| `"completed"` \| `"failed"` |
| `url` | string | 결과 URL (completed일 때만) |
| `error` | string | 에러 메시지 (failed일 때만) |

> **참고:** `progress` 필드는 없다. 서버가 정확한 진행률을 계산할 근거가 없다.

### 에러

| 상태 코드 | 설명 |
|-----------|------|
| 404 | ID를 찾을 수 없음 |

---

## GET /api/result/:id

분석 결과를 조회한다. 웹 프론트엔드가 호출한다.

### 요청

```http
GET /api/result/a8f3k2x9p1m7n4b6
```

### 응답

```http
HTTP/1.1 200 OK
Content-Type: application/json
```

**분석 중:**
```json
{
  "id": "a8f3k2x9p1m7n4b6",
  "status": "pending",
  "createdAt": "2026-12-25T12:00:00Z"
}
```

**분석 실패:**
```json
{
  "id": "a8f3k2x9p1m7n4b6",
  "status": "failed",
  "error": "분석 중 오류가 발생했어요",
  "createdAt": "2026-12-25T12:00:00Z"
}
```

> **error 필드:** 사용자에게 보여줄 짧은 문구만 담는다. 내부 예외 메시지는 넣지 않는다.

**분석 완료:**
```json
{
  "id": "a8f3k2x9p1m7n4b6",
  "status": "completed",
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
      "heatmap": [[0, 5, 12, ...], ...],
      "timedLines": 12480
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
      "ratio": 64,
      "categoryShares": {
        "버전 관리": 64,
        "JavaScript": 36
      },
      "uncategorizedRatio": 36
    }
  }
}
```

### 응답 필드

| 필드 | 타입 | 설명 |
|------|------|------|
| `id` | string | 분석 ID |
| `status` | string | `"pending"` \| `"completed"` \| `"failed"` |
| `createdAt` | string | 생성 시각 (ISO 8601) |
| `error` | string | 사용자용 에러 메시지 (failed일 때만) |
| `expiresAt` | string | 만료 시각 (completed일 때만) |
| `shell` | string | 셸 종류 (completed일 때만) |
| `timezone` | string | 사용자 시간대 (completed일 때만) |
| `cards` | object | 카드별 데이터 (completed일 때만) |

웹 프론트엔드는 `status` 필드로 분기하여 "분석 중...", "분석 실패", 결과 화면을 보여준다.

### 카드 필드 상세

카드 필드 정의는 `docs/card.md` 참고.

**건너뛴 카드:** `docs/card.md`의 표시 조건을 만족하지 못한 카드는 값이 `null`이다.

```json
{
  "cards": {
    "intro": { ... },
    "top5": [ ... ],
    "busiest": null,
    "typo": null,
    "sequence": { ... },
    "alias": null,
    "type": { ... }
  }
}
```

**시간 기록이 없는 필드:** 카드 1의 `firstDate`, `lastDate`, `activeDays`는 실행 시각이 없는 bash 기록에서 `null`이다.

**busiest.weekday 기준:** 1=월요일, 2=화요일, ... , 7=일요일 (ISO 8601)

**busiest.heatmap 형식:** 7x24 2차원 배열. `heatmap[weekday-1][hour]`로 접근. 예: 화요일 23시 → `heatmap[1][23]`

### 에러

| 상태 코드 | 설명 |
|-----------|------|
| 404 | ID를 찾을 수 없음 (만료 포함) |

> **참고:** pending이나 failed 상태는 에러가 아니라 200 OK + status 필드로 응답한다.

---

## DELETE /api/result/:id

결과를 즉시 삭제한다. 삭제 토큰이 필요하다.

> **중요:** 결과 링크는 SNS에 공유되므로, 링크만으로 삭제되면 안 된다.

### 요청

```http
DELETE /api/result/a8f3k2x9p1m7n4b6
Authorization: Bearer dt_7f3a9c2e1b4d8f6a
```

### 응답

```http
HTTP/1.1 204 No Content
```

### 에러

| 상태 코드 | 설명 |
|-----------|------|
| 403 | 삭제 토큰이 틀림 |
| 404 | ID를 찾을 수 없음 |

---

## 공통 사항

### 서버 주소

기본값: `https://api.shellwrap.dev`

환경 변수 `SHELLWRAP_API_URL`로 바꿀 수 있다. 가짜 서버 테스트에 사용.

```bash
SHELLWRAP_API_URL=http://localhost:3000 shellwrap upload
```

### 요청 제한

- 본문 최대 크기: 10MB
- 분당 요청 제한: IP당 60회
- 초과 시: 429 Too Many Requests

> **배포 참고:** 현재는 `getRemoteAddr()`로 클라이언트 IP를 판단한다.
> Nginx 등 리버스 프록시 뒤에 배포할 때는 `ClientIpExtractor` 클래스에서
> `X-Forwarded-For` 헤더 처리를 추가해야 한다.

### 데이터 보관

- 결과는 7일 후 자동 삭제
- `DELETE` 호출 시 즉시 삭제

### CLI 폴링 전략

1. 업로드 후 즉시 첫 상태 조회
2. `pending`이면 2초 간격으로 재조회
3. 최대 60초(30회) 폴링
4. `completed` 또는 `failed`면 폴링 중단
5. **60초 타임아웃:** 실패로 처리하지 않음. 링크를 다시 보여주며 "분석이 오래 걸리고 있어요. 잠시 후 링크를 열어 확인하세요"로 종료

```
업로드 → 링크 출력 → 2초 대기 → 상태 조회 → ...
                      ↑__________________|
                      (pending이면 반복, 최대 60초)
```

### 삭제 토큰 저장

CLI는 업로드 응답의 `id`와 `deleteToken`을 로컬에 저장한다.

**경로:** `~/.config/shellwrap/uploads.json`

**파일 권한:** 600 (본인만 읽기·쓰기)

```json
{
  "uploads": [
    {
      "id": "a8f3k2x9p1m7n4b6",
      "deleteToken": "dt_7f3a9c2e1b4d8f6a",
      "url": "https://shellwrap.dev/r/a8f3k2x9p1m7n4b6",
      "createdAt": "2026-12-25T12:00:00Z"
    }
  ]
}
```

**정리 규칙:**
- `shellwrap delete <id>` 실행 시 이 파일에서 해당 ID의 `deleteToken`을 찾아 사용
- 삭제 성공(204) 또는 이미 없음(404) 시 해당 항목을 파일에서 제거
- `createdAt` 기준 7일 지난 항목은 다음 업로드 시 자동 정리 (서버에서 이미 만료됨)

---

## CLI 명령어 정리

| 명령어 | 설명 |
|--------|------|
| `shellwrap scan` | 로컬 분석만. 결과 파일(`shellwrap-scan.json`) 저장 |
| `shellwrap upload` | scan → 업로드 전 확인 화면 → 업로드 → 폴링 |
| `shellwrap upload --dry-run` | 서버에 보내지 않고 요청 본문 요약만 출력 |
| `shellwrap delete <id>` | `~/.config/shellwrap/uploads.json`에서 토큰을 찾아 삭제 요청 |

---

## 3일차 CLI 개발 가이드

서버가 아직 없으므로 가짜 서버(mock)로 테스트한다.

### 방법 1: --dry-run 옵션

```bash
shellwrap upload --dry-run
```

서버 호출 없이 요청 본문 요약만 출력하고 종료.

### 방법 2: Mock 서버

간단한 Express 서버로 위 API를 흉내:

```javascript
let callCount = 0;

app.post('/api/upload', (req, res) => {
  callCount = 0;
  res.status(202).json({
    id: 'test1234567890ab',
    url: 'http://localhost:3000/r/test1234567890ab',
    status: 'pending',
    deleteToken: 'dt_mock_token_123'
  });
});

app.get('/api/status/:id', (req, res) => {
  callCount++;
  // 처음 2번은 pending, 3번째부터 completed
  if (callCount < 3) {
    res.json({ id: req.params.id, status: 'pending' });
  } else {
    res.json({
      id: req.params.id,
      status: 'completed',
      url: `http://localhost:3000/r/${req.params.id}`
    });
  }
});

app.delete('/api/result/:id', (req, res) => {
  const auth = req.headers.authorization;
  if (!auth || !auth.startsWith('Bearer ')) {
    return res.status(403).json({ error: 'Missing token' });
  }
  res.status(204).end();
});
```

4일차에 실제 서버를 만들 때 이 문서와 동일하게 구현하면 CLI 수정 없이 연결된다.
