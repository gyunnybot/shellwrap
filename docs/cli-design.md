# CLI 설계 문서

CLI의 기록 읽기, 정규화, 처리 흐름을 정리한 문서다.

---

## 처리 순서

```
1. 기록 읽기 → 2. 가리기 → 3. 정규화
                  │
                  ├─→ 가린 상태의 원래 명령어 (단축키 카드 계산에만 CLI 내부 사용)
                  │
                  └─→ 정규화된 명령어 (서버로 업로드)
```

가린 상태의 원래 명령어는 단축키 카드 계산(`docs/card.md` 카드 6)에만 CLI 안에서 쓰고, 서버로 보내지 않는다.

---

## 기록 읽기

### 셸과 파일 찾기 순서

1. `--file`, `--shell` 옵션
2. `$HISTFILE` 환경 변수
3. `$SHELL` 환경 변수로 셸 판단 → 기본 경로
4. `~/.zsh_history`, `~/.bash_history` 중 존재하는 파일

### bash 히스토리

**시각 줄 형식:** 10자리 숫자로 된 `#1700000000` 형태만 인정한다.

```
#1735000000
git commit -m "fix"
#1735000060
npm install
```

**여러 줄 명령어:** 줄 끝 `\`로 이어지는 줄

### zsh 히스토리

**확장 히스토리 형식:** `: 타임스탬프:0;명령어`

```
: 1735000000:0;git commit -m "fix"
: 1735000060:0;npm install
```

**여러 줄 명령어:** `: 타임스탬프:0;` 패턴이 없는 줄은 이전 명령어의 연속

```
: 1700000000:0;echo "hello
world"
```
→ `echo "hello\nworld"` 하나의 명령어

### zsh metafy 처리

zsh는 0x00, 0x83, 그리고 내부 특수 바이트 구간을 `0x83` + `(원래 바이트 XOR 0x20)` 형태로 인코딩한다. 우리 구현은 범위와 상관없이 `0x83` 마커만 보고 되돌린다.
- `0x83` 마커 다음 바이트를 XOR 0x20으로 디코딩
- 파일 끝에 `0x83`만 있으면 (다음 바이트 없음) 건너뜀

### totalLines 정의

`totalLines`는 **파싱 완료 후** 명령어 수다.
- 여러 줄 명령어는 합쳐서 1줄로 센다
- 타임스탬프 줄, 빈 줄은 제외

---

## 정규화 규칙

가린 명령어를 서버로 보낼 형태로 정리한다. `NORMALIZER_VERSION`으로 버전을 관리해 서버가 같은 규칙으로 해석한다.

### 토큰화

[shell-quote](https://www.npmjs.com/package/shell-quote) 라이브러리로 셸 문법을 토큰화한다.
- 따옴표 안의 `|`, `;`를 분리하지 않음
- glob 패턴(`*.js`)을 별도 토큰으로 처리

### 명령어 분리

파이프(`|`), `&&`, `||`, `;`로 명령어를 분리한다.

```
cat a | grep b && echo done
```
→ `cat`, `grep`, `echo` 세 명령어로 분리

### 건너뛰는 앞단어

명령어 위치에서 아래 단어는 건너뛰고 다음 단어를 명령어로 본다.
- `sudo`, `time`, `nohup`, `env`, `command`, `exec`
- 환경 변수 지정 (`VAR=value`)

```
sudo -u www npm install
```
→ 명령어는 `npm`

### 서브커맨드 인식

**계층적 사전 방식:** 도구별로 서브커맨드 사전을 정의하고, 사전에 있는 단어만 서브커맨드로 유지한다.

```typescript
{
  git: {
    stash: { pop: {}, list: {}, apply: {} },
    commit: {},
    push: {},
    // ...
  },
  docker: {
    compose: { up: {}, down: {}, ... },
    run: {},
    // ...
  }
}
```

**규칙:**
- 사전에 있으면 서브커맨드로 유지
- 사전에 없으면 `<ARG>`로 정규화
- 하위 사전이 비어있으면 같은 레벨로 처리 (예: `./gradlew clean package`)
- 옵션 사이에 있어도 서브커맨드 인식 (예: `docker compose -f dev.yml up` → `up` 인식)

**등록된 도구:** git, docker, docker-compose, kubectl, npm, yarn, pnpm, pip, poetry, cargo, go, aws, gcloud, az, gh, brew, systemctl, terraform, helm, make, ./gradlew, gradle, ./mvnw, mvn

### 인자 분류

| 형태 | 판정 | 예시 |
|------|------|------|
| `/`, `~/`, `./`, `../`로 시작 | `<PATH>` | `/etc/hosts`, `./app.js` |
| `/`를 포함 | `<PATH>` | `src/index.ts` |
| `.확장자` 형태 | `<PATH>` | `package.json`, `app.min.js`, `archive.tar.gz` |
| 그 외 | `<ARG>` | `--verbose`, `origin`, `main` |

### 옵션에 붙은 값 가리기

| 형태 | 처리 | 예시 |
|------|------|------|
| `--name=값` | `--name=<ARG>` | `--config=dev.json` → `--config=<ARG>` |
| `-p값` (숫자, `:`, `/` 포함) | `-p<ARG>` | `-p8080:80` → `-p<ARG>` |
| `-xzvf` (영문자만) | 그대로 | `-xzvf` |

### 경로 형태 명령어

| 형태 | 처리 | 예시 |
|------|------|------|
| `./gradlew`, `./mvnw` | 그대로 유지 | 사전에 등록됨 |
| 그 외 경로 | `<PATH>` | `/usr/local/bin/node` → `<PATH>` |

### 정규화 예시

| 원래 명령어 | 정규화 결과 |
|-------------|-------------|
| `git commit -m "fix bug"` | `git commit -m <ARG>` |
| `docker compose -f docker-compose.dev.yml up -d` | `docker compose -f <ARG> up -d` |
| `./gradlew clean bootJar` | `./gradlew clean bootJar` |
| `ssh -p 2222 user@host` | `ssh -p<ARG> <ARG>` |
| `cat /etc/hosts \| grep localhost` | `cat <PATH> \| grep <ARG>` |

---

## shell-quote 처리 주의점

1. **glob 토큰:** `{ op: 'glob', pattern: '*.js' }` 형태로 반환됨. 연산자 판단(`isOperator`)보다 먼저 체크
2. **주석:** `{ comment: '...' }` 형태로 반환됨. 무시
3. **연산자:** `{ op: '|' }` 형태로 반환됨. 파이프라인, 리다이렉션 처리
