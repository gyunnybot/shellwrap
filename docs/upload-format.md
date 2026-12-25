# 업로드 데이터 형식

CLI가 서버로 보내는 데이터 형식. `shellwrap scan` 명령의 결과 파일과 동일하다.

## 필드

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `shell` | `"bash"` \| `"zsh"` | 셸 종류 |
| `timezone` | `string` | 사용자 시간대 (IANA 형식, 예: `Asia/Seoul`) |
| `normalizerVersion` | `number` | 정규화 버전. 서버가 같은 버전으로 해석 |
| `summary.totalLines` | `number` | 분석한 명령어 줄 수 |
| `summary.skippedLines` | `number` | 건너뛴 줄 수 (파싱 실패 등) |
| `summary.timedLines` | `number` | 실행 시각이 있는 줄 수 |
| `summary.maskedItems` | `number` | 가린 항목 수 |
| `summary.maskedByRule` | `Record<string, number>` | 규칙별 가린 항목 수 |
| `commands[].normalized` | `string` | 정규화된 명령어 |
| `commands[].timestamp` | `number` \| `null` | 실행 시각 (Unix timestamp, 없으면 null) |

## 예시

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
    },
    {
      "normalized": "npm install",
      "timestamp": 1735000060
    }
  ]
}
```

## 필드 이름 대응 (docs/card.md)

| card.md 필드 | 이 형식 필드 |
| --- | --- |
| 명령어 줄 | `commands[].normalized` |
| 순서 | `commands` 배열 인덱스 |
| 실행 시각 | `commands[].timestamp` |
| 사용자 시간대 | `timezone` |
| 셸 종류 | `shell` |
| totalLines | `summary.totalLines` |
| timedLines | `summary.timedLines` |
