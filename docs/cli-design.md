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
| `docker compose -f docker-compose.dev.yml up -d` | `docker compose -f <PATH> up -d` |
| `./gradlew clean bootJar` | `./gradlew clean bootJar` |
| `ssh -p 2222 user@host` | `ssh -p<ARG> <ARG>` |
| `cat /etc/hosts \| grep localhost` | `cat <PATH> \| grep <ARG>` |

---

## shell-quote 처리 주의점

1. **glob 토큰:** `{ op: 'glob', pattern: '*.js' }` 형태로 반환됨. 연산자 판단(`isOperator`)보다 먼저 체크
2. **주석:** `{ comment: '...' }` 형태로 반환됨. 무시
3. **연산자:** `{ op: '|' }` 형태로 반환됨. 파이프라인, 리다이렉션 처리

---

## 명령어 설치 여부 확인

오타 카드(카드 4)에서 "설치되지 않은 명령어"를 찾기 위해 사용한다. 단축키 카드(카드 6)에서 단축키 이름이 기존 명령어와 겹치는지 확인할 때도 재사용한다.

### 보안 모델

**셸 실행 없이 파일 시스템만 확인한다.**

```typescript
// ❌ 위험: 셸 명령 삽입 가능 (사용자 히스토리에서 온 값)
exec(`command -v ${commandName}`);

// ✅ 안전: 파일 시스템 직접 확인
fs.access(path.join(dir, commandName), fs.constants.X_OK);
```

### 확인 순서

```
1. 이름에 / 포함 → 확인 대상 제외 (경로 형태)
2. 플레이스홀더 (<PATH> 등) → 확인 대상 제외
3. 셸 내장 명령/예약어 → 설치됨
4. PATH 디렉토리의 실행 파일 → 설치됨
5. 그 외 → 설치 안 됨
```

### 성능 최적화

명령어마다 PATH를 탐색하지 않고, PATH 디렉토리별로 한 번씩 `readdir`하여 "설치된 실행 파일 집합"을 미리 구축한다.

```typescript
// 1. PATH의 모든 디렉토리에서 실행 파일 목록 수집 (1회)
const installedExecutables = await collectInstalledExecutables();

// 2. 집합으로 O(1) 확인
installedExecutables.has(commandName);
```

### 실행 파일 판단 조건

- 일반 파일 또는 심볼릭 링크 (디렉토리 제외)
- 실행 권한 (`fs.constants.X_OK`)

### 셸 내장 명령/예약어

bash 또는 zsh의 내장 명령과 예약어 (합집합):
- 공통: `cd`, `echo`, `export`, `source`, `alias`, `history`, `exit` 등
- 예약어: `if`, `then`, `else`, `fi`, `for`, `while`, `do`, `done`, `case`, `esac` 등
- zsh: `whence`, `where`, `functions`, `rehash`, `bindkey`, `zle`, `compdef` 등
- bash: `help`, `bind`, `logout`, `caller`

전체 목록은 `cli/src/system/shell-builtins.ts` 참조.

### 알려진 한계

**별칭(alias)과 셸 함수는 확인 불가**

PATH 확인으로는 사용자의 별칭과 셸 함수를 찾을 수 없다. 다음은 "설치되지 않음"으로 분류된다:

| 종류 | 예시 |
|------|------|
| oh-my-zsh 기본 별칭 | `gst` (git status), `gco` (git checkout), `ll` (ls -l) |
| 사용자 정의 별칭 | `alias k='kubectl'`, `alias dc='docker-compose'` |
| 셸 함수로 동작하는 도구 | `nvm`, `conda`, `rvm`, `pyenv`, `rbenv` |

**완화 방법:**

오타 판단 시 "원래 명령어가 오타보다 10배 이상 많이 쓰임" 조건으로 필터링한다. 자주 쓰는 별칭은 오타보다 훨씬 많이 사용되므로 대부분 걸러진다.

---

## 단축키 후보 계산

카드 6(단축키 선물)을 위해 자주 입력하는 긴 명령어에 단축키를 추천한다. 단축키 설정 줄에는 원래 경로가 들어 있으므로 CLI에서만 계산하고, 서버에는 정규화된 정보만 보낸다.

### 결과 구조

```typescript
interface AliasSuggestionResult {
  // 서버 업로드용
  payload: {
    command: string;       // 정규화된 명령어
    count: number;         // 등장 횟수
    length: number;        // 원래 명령어 글자 수
    suggestedAlias: string; // 추천 단축키 이름
  };
  // 터미널 출력용 (서버로 보내지 않음)
  local: {
    originalCommand: string; // 가린 명령어 (정규화 전)
    aliasLine: string;       // alias 설정 줄
  };
}
```

### 후보 선정 조건

1. **20글자 이상**: 짧은 명령어는 단축키 효과가 적다.
2. **10회 이상**: 충분히 자주 쓰이는 명령어만.
3. **[MASKED] 미포함**: 민감 정보가 포함된 명령어는 단축키로 추천하지 않는다.
4. **줄바꿈 미포함**: 여러 줄 명령어는 alias로 쓰기 어렵다.

### 점수 계산

```
점수 = 글자 수 × 등장 횟수
```

줄일 수 있는 총 타자 수가 가장 많은 명령어를 선택한다.

**동점 처리:**
1. 점수가 높은 것
2. 횟수가 많은 것
3. 사전순으로 앞선 것

### 단축키 이름 생성

명령어 이름과 서브커맨드의 첫 글자를 이어 만든다.

| 명령어 | 단축키 |
|--------|--------|
| `docker compose up` | `dcu` |
| `git commit` | `gc` |
| `kubectl get pods` | `kgp` |

**연결 명령어 처리:**

`&&`, `;`, `|`로 연결된 명령어는 각 부분에서 첫 글자를 추출한다.

| 명령어 | 단축키 |
|--------|--------|
| `cd <ARG> && npm run dev` | `cnrd` |
| `git add <ARG> && git commit` | `gagc` |

**최소 2글자:**

단일 명령어의 경우 명령어 이름에서 추가 글자를 가져온다.

### 충돌 회피

단축키 이름이 아래와 겹치면 다른 이름을 생성한다.

1. **셸 내장 명령/예약어**: `cd`, `if`, `for` 등
2. **설치된 실행 파일**: 3단계에서 수집한 집합
3. **히스토리 명령어 이름**: oh-my-zsh 별칭 등 (`gc`, `gst`, `gco`)

**회피 전략:**
1. 조각에서 글자 추가 (`dcu` → `dcup`)
2. 숫자 붙이기 (`gc` → `gc2`)
3. 최후의 수단: `_alias` 접미사

### alias 설정 줄 생성

작은따옴표 안에 명령어를 넣고, 명령어 안의 `'`는 `'\''`로 이스케이프한다.

```bash
# 일반
alias dcu='docker compose up'

# 작은따옴표 포함
alias eh='echo '\''hello world'\'''
```

### 셸 설정 파일 안내

셸 종류와 운영체제에 따라 다른 파일을 안내한다.

| 셸 | 운영체제 | 파일 |
|----|----------|------|
| zsh | 모두 | `~/.zshrc` |
| bash | Linux | `~/.bashrc` |
| bash | macOS | `~/.bash_profile` |

### 개인정보 처리

- **서버로 보내는 것**: 정규화된 명령어, 횟수, 글자 수, 단축키 이름
- **터미널에만 출력**: alias 설정 줄 (실제 경로 포함)

```
$ shellwrap upload
...
💡 단축키 추천:
   docker compose -f docker-compose.dev.yml up -d를 214번 입력했어요.
   아래 줄을 ~/.zshrc에 추가하면 dcup으로 쓸 수 있어요:

   alias dcup='docker compose -f docker-compose.dev.yml up -d'
```
