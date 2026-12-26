# 민감 정보 가리기 규칙

CLI가 명령어에서 민감 정보를 찾아 `[MASKED]`로 바꾸는 규칙을 정리한 문서다.

## 설계 원칙

1. **놓치는 것보다 더 많이 가리기:** 비밀번호가 서버로 전송되는 것보다 일부 정상 값이 가려지는 게 낫다.
2. **변수 참조는 가리지 않음:** `$PASSWORD`, `${API_KEY}` 같은 변수 참조는 실제 값이 아니므로 유지.
3. **옵션 이름은 유지:** `--password=[MASKED]`처럼 어떤 옵션인지는 남기고 값만 가림.
4. **키워드는 단어 경계로 판단:** `KEYBOARD`의 `KEY`는 가리지 않음. `_`로 구분된 `API_KEY`만 가림.
5. **원본 값은 출력하지 않음:** 가리기 전 원래 값(`MaskResult.original`, `MaskMatch.matched`)은 결과 파일, 터미널 출력, 로그에 절대 남기지 않는다.

---

## 규칙 1: 알려진 토큰 접두사 (token-prefix)

주요 서비스의 API 키/토큰 형식을 정규식으로 매칭한다.

### 등록된 접두사

| 서비스 | 패턴 | 예시 |
|--------|------|------|
| OpenAI | `sk-` + 영숫자/`-`/`_` 20자 이상 | `sk-proj-abc123...` |
| Anthropic | `sk-ant-` + 영숫자/`-`/`_` (위 패턴에 포함) | `sk-ant-api03-...`, `sk-ant-sid01-...` |
| GitHub PAT | `ghp_`, `gho_`, `ghs_`, `ghr_`, `ghu_` + 36자 | `ghp_xxxxxxxxxxxx` |
| GitHub PAT (new) | `github_pat_` + 22자 | `github_pat_xxxxxxxx` |
| AWS Access Key | `AKIA` 또는 `ASIA` + 16자 대문자+숫자 | `AKIAIOSFODNN7EXAMPLE` |
| Slack | `xoxb-`, `xoxp-`, `xoxa-`, `xoxr-`, `xoxs-` | `xoxb-123-456-abc` |
| npm | `npm_` + 36자 | `npm_xxxxxxxxxxxx` |
| PyPI | `pypi-` + 16자 이상 | `pypi-xxxxxxxx` |
| GitLab PAT | `glpat-` + 20자 | `glpat-xxxxxxxxxxxx` |
| Google API | `AIza` + 35자 | `AIzaSyxxxxxxxxxx` |
| Stripe | `sk_live_`, `sk_test_`, `rk_live_` + 24자 | `sk_live_xxxxxxxx` |
| JWT | `eyJ` + `.`으로 나뉜 3부분 | `eyJhbGc...` |

---

## 규칙 2: 비밀번호 옵션 (password-option)

CLI 옵션으로 전달되는 비밀번호를 가린다.

### 패턴

| 패턴 | 적용 범위 | 예시 |
|------|-----------|------|
| `-p` 붙여쓰기 | **mysql 계열에만** (mysql, mysqldump, mysqladmin, mariadb) | `mysql -pSecret123` |
| `--password=값` | 모든 명령어 | `--password=abc123` |
| `--password 값` | 모든 명령어 | `--password abc123` |
| `--token`, `--secret`, `--api-key`, `--auth` | 모든 명령어 | `--token=xxx` |
| `curl -u user:pass` | curl 명령어 | `curl -u admin:secret` |
| `http/https -a user:pass` | HTTPie 명령어 | `http -a user:secret api.example.com` |
| `Authorization: Bearer/Basic` | HTTP 헤더 | `-H "Authorization: Bearer xxx"` |
| `sshpass -p 값` | sshpass 명령어 | `sshpass -p mypass ssh` |
| `redis-cli -a`, `--pass` | redis-cli 명령어 | `redis-cli -a MyRedisPassword` |
| `mongo -p`, `cqlsh -p` | MongoDB, Cassandra | `mongo -p MongoPassword` |
| `docker/podman login -p` | 컨테이너 로그인 | `docker login -p password` |
| `az login -p` | Azure CLI | `az login -p AzurePassword` |
| `openssl -passin/-passout pass:` | OpenSSL 암호화 | `openssl enc -pass pass:secret` |
| `gpg --passphrase` | GPG 암호화 | `gpg --passphrase secret -c file` |
| `htpasswd -b user pass` | Apache htpasswd | `htpasswd -b file user password` |
| `keytool/jarsigner -storepass/-keypass` | Java 키스토어 | `keytool -storepass secret` |
| `ssh-keygen -N/-P` | SSH 키 암호 | `ssh-keygen -N newpass` |
| `sqlplus user/pass@db` | Oracle SQL*Plus | `sqlplus scott/tiger@orcl` |
| `kubectl --from-literal=민감키=값` | Kubernetes | `--from-literal=password=secret` |
| `helm --set 민감키=값` | Helm | `--set secrets.password=secret` |
| `aws configure set aws_secret_access_key` | AWS CLI | `aws configure set aws_secret_access_key xxx` |
| `mvn -D민감키=값` | Maven | `mvn -Dpassword=secret` |
| `gradle -P민감키=값` | Gradle | `gradle -PnexusPassword=secret` |
| `poetry/composer config http-basic.* user pass` | 패키지 매니저 | `poetry config http-basic.pypi user pass` |
| `nuget setapikey` | NuGet | `nuget setapikey xxx` |
| `ansible_ssh_pass=`, `ansible_become_pass=` | Ansible | `--extra-vars "ansible_ssh_pass=xxx"` |

### 설계 결정: `-p`는 mysql 계열에만

**이유:** `-p`는 많은 명령어에서 다른 의미로 쓰인다.
- `mkdir -p dir` → 부모 디렉토리 생성
- `ssh -p 2222 host` → 포트 번호
- `pg_dump -p 5432 db` → 포트 번호
- `docker run -p8080:80 nginx` → 포트 매핑

mysql 계열 명령어(`mysql`, `mysqldump`, `mysqladmin`, `mariadb`)에서만 `-p` 뒤에 붙은 값을 비밀번호로 인식한다.

---

## 규칙 3: 환경 변수 대입 (env-assignment)

민감한 이름을 가진 환경 변수에 값을 대입하는 경우를 가린다.

### 민감 키워드 (대소문자 무시)

```
KEY, TOKEN, SECRET, PASSWORD, PASSWD, PASS, CREDENTIAL, CREDENTIALS, AUTH
```

단어 경계(`.`, `_`, `-`, camelCase)로 분리한 뒤 위 키워드와 일치하는 단어가 있으면 민감 키로 판단한다. `api` + `key`가 연속해서 나와도 민감 키로 판단한다.

### 명시적 화이트리스트

단어 경계 분리로 못 잡는 환경 변수를 명시적으로 화이트리스트에 넣는다:

| 환경 변수 | 용도 |
|-----------|------|
| `PGPASSWORD` | PostgreSQL 비밀번호 |
| `MYSQL_PWD` | MySQL 비밀번호 (deprecated) |
| `REDISCLI_AUTH` | Redis CLI 인증 |
| `SSHPASS` | sshpass 명령어용 |

### 소문자 키=값 패턴 (폼 데이터)

```
password, passwd, token, secret, api_key, apikey, auth, client_secret
```

### 판단 기준: 단어 경계

키워드가 `_`로 구분된 **독립된 단어**일 때만 가린다.

| 변수명 | 판정 | 이유 |
|--------|------|------|
| `API_KEY` | ✅ 가림 | `KEY`가 독립된 단어 |
| `DB_PASSWORD` | ✅ 가림 | `PASSWORD`가 독립된 단어 |
| `KEYBOARD` | ❌ 안 가림 | `KEY`가 단어의 일부 |
| `MONKEY` | ❌ 안 가림 | `KEY`가 단어의 일부 |

### 따옴표 처리

따옴표로 감싼 값도 처리한다:
```bash
export API_KEY="sk-abc123"  # 가림
export API_KEY='sk-abc123'  # 가림
```

### 소문자 키=값 패턴

폼 데이터나 쿼리 문자열에서 쓰이는 소문자 키도 가린다.

| 패턴 | 예시 | 결과 |
|------|------|------|
| `password=값` | `curl -d "password=secret"` | `password=[MASKED]` |
| `token=값` | `curl -d "token=abc123"` | `token=[MASKED]` |
| `secret=값` | `curl -d "secret=xyz"` | `secret=[MASKED]` |
| `api_key=값` | `curl -d "api_key=key123"` | `api_key=[MASKED]` |

값은 공백, `&`, 따옴표에서 끝난다.

### YAML 형식

`키: 값` 형태도 가린다. 단, 값이 변수 참조이면 가리지 않는다.

| 명령어 | 결과 | 이유 |
|--------|------|------|
| `password: hunter2` | `password: [MASKED]` | 실제 값 |
| `password: ${DB_PASSWORD}` | (그대로) | 변수 참조 |
| `token: $TOKEN` | (그대로) | 변수 참조 |

---

## 규칙 4: URL 속 계정 정보 (url-credential)

URL에 포함된 `user:password@` 형태의 인증 정보를 가린다.

### 예시

```
https://admin:secret123@api.example.com
mysql://root:password@localhost/db
```

### 포트와 구분

`:` 뒤가 순수 숫자이고 `@`가 아니라 `/`가 오면 포트로 판단:
```
https://example.com:8080/path  # 포트, 가리지 않음
https://user:8080@example.com  # 비밀번호, 가림 (뒤에 @가 있음)
```

---

## 규칙 5: 고엔트로피 무작위 문자열 (high-entropy)

API 키나 토큰처럼 보이는 무작위 문자열을 엔트로피 기반으로 탐지한다.

### 조건 (모두 충족해야 함)

| 조건 | 설명 |
|------|------|
| 길이 16자 이상 | 짧은 문자열은 제외 |
| 영문자+숫자 혼합 | 둘 다 포함되어야 함 |
| `/`, `.` 미포함 | 경로, 도메인, 파일명 제외 |
| 단어 연결 형태 아님 | `platform-browser-dynamic` 같은 패턴 제외 |
| 안전 패턴 아님 | git hash, UUID, semver 제외 |
| 엔트로피 3.5+ | Shannon entropy 기준 |

### 안전 패턴 (가리지 않음)

| 패턴 | 예시 |
|------|------|
| git commit hash (40자 hex) | `a1b2c3d4e5...` |
| sha256 (64자 hex) | `sha256:abc123...` |
| git short hash (7-8자 hex) | `a1b2c3d` |
| UUID | `550e8400-e29b-41d4-a716-446655440000` |
| semver | `v1.2.3`, `1.0.0-beta` |

### 엔트로피란?

Shannon entropy는 문자열의 무작위성을 측정한다.
- 모든 문자가 다르면 높은 엔트로피
- 반복되는 패턴이 많으면 낮은 엔트로피

16자 문자열에서 최대 엔트로피는 log₂(16) = 4.0 bits/char.
기준값 3.5는 약간의 반복을 허용하면서 무작위 토큰을 잡기 위한 값이다.

---

## 초안 측정 결과 (2일 차)

테스트 데이터 60개(가려야 하는 34개 + 가리면 안 되는 26개) 기준:

| 지표 | 결과 |
|------|------|
| 탐지율 (Detection Rate) | **100%** (34/34) |
| 오탐률 (False Positive Rate) | **0%** (0/26) |

> **주의:** 이 테스트 데이터는 규칙과 함께 만든 것이라 최종 지표가 아니다. 아래 "최종 평가"에서 별도로 준비한 200줄 테스트 데이터로 다시 측정한다.

---

## 최종 평가

### 측정 방식

| 지표 | 정의 |
|------|------|
| **탐지율 (항목 단위)** | 비밀 값 전체가 가려진 항목 수 ÷ 전체 비밀 항목 수. 일부만 가려지면 놓친 것으로 셈 |
| **오탐률 (줄 단위)** | 비밀 값이 없는 줄 중 무엇이든 가려진 줄 수 ÷ 비밀 값이 없는 전체 줄 수 |
| **줄 단위 탐지율** (참고) | 비밀 값이 있는 줄 중 모든 비밀이 가려진 줄의 비율 |

### 평가 데이터

- 위치: `cli/test/fixtures/masking-eval/`
- 총 200줄 (비밀 값 있는 줄 ~120줄, 없는 줄 ~80줄)
- 실제 개발자가 터미널에서 비밀 값을 노출하는 흔한 사례에서 수집
- 현재 규칙으로 못 잡는 사례도 포함하여 정직한 측정

### 측정 결과

| 단계 | 탐지율 (항목) | 오탐률 (줄) | 줄 단위 탐지율 | 커밋 |
|------|--------------|------------|---------------|------|
| 개선 전 (기준값) | 67.8% (82/121) | 4.7% (4/85) | 69.6% (80/115) | `dc83ae4` |
| 버그 수정 후 | 67.8% (82/121) | 0.0% (0/85) | 69.6% (80/115) | `ea356c9` |
| 규칙 개선 후 | **95.9%** (116/121) | **0.0%** (0/85) | **95.7%** (110/115) | (3일 차) |

#### 버그 수정 내용 (ea356c9)

- `/` 제외 조건: 경로/도메인의 일부인 문자열은 고엔트로피 검사에서 제외
- 변수 참조 판단: `isVariableReference` 함수로 통합, 따옴표 안 `$VAR`도 처리
- 적용 대상: mysql `-p`, `--password`, `curl -u`, Authorization 헤더, `sshpass -p`

#### 규칙 개선 내용 (3일 차)

**password-option 규칙 확장:**
- DB 클라이언트: `redis-cli -a`, `--pass`, `mongo -p`, `cqlsh -p`
- 클라우드/컨테이너: `az login -p`, `docker/podman login -p`
- 암호화: `openssl -passin/-passout pass:`, `gpg --passphrase`
- 인증: `htpasswd -b`, `keytool/jarsigner -storepass/-keypass`, `ssh-keygen -N/-P`
- Oracle: `sqlplus user/pass@db`
- Kubernetes: `kubectl --from-literal=민감키=값`, `helm --set 민감키=값`
- 빌드/패키지: `mvn -D민감키=`, `gradle -P민감키=`, `poetry/composer config`, `nuget setapikey`
- 기타: `aws configure set aws_secret_access_key`, `ansible_ssh_pass=`, HTTPie `-a`

**env-assignment 규칙 확장:**
- 명시적 화이트리스트: `PGPASSWORD`, `MYSQL_PWD`, `REDISCLI_AUTH`, `SSHPASS`
- 소문자 키: `client_secret` 추가
- 민감 키 판단: `isSensitiveKeyName()` 공통 함수 도입 (`.`, `_`, `-`, camelCase 경계 분리)

---

## 알려진 한계

현재 규칙으로 잡을 수 없거나, 오탐 위험이 높아 의도적으로 제외한 패턴:

| 패턴 | 예시 | 제외 이유 |
|------|------|-----------|
| heredoc (`<<<`) | `docker secret create ... <<< 'password'` | 따옴표 안 값을 일반적으로 가리면 오탐 급증 |
| echo 명령 | `echo -n 'secret' \| base64` | 모든 echo 인자를 가리면 오탐 급증 |
| gem --otp | `gem push --otp=123456` | OTP는 일회용이고 짧은 숫자여서 오탐 위험 |
| 일반적인 키 이름 | `--from-literal=key=value` | "key", "value" 같은 일반 단어는 민감하지 않음 |

---

## 평가 데이터 변경 기록

평가 데이터는 "정답 표시가 잘못된 경우"에만 수정할 수 있다. 규칙이 못 잡는다는 이유로 데이터를 바꾸면 안 된다.

| 날짜 | 변경 내용 | 이유 |
|------|-----------|------|
| 2026-12-26 | 187줄 → 200줄 (13줄 추가) | 규칙 수정 전, 목표 줄 수(200)를 맞추기 위해 ssh, crypto, registry 범주와 무해한 줄에서 흔한 사례 추가 |
| 2026-12-26 | safe-hash 범주 해시 길이 수정 | git commit hash 44자→40자, sha256 67자→64자. 안전한 해시로 표시했지만 실제 해시 길이가 아니어서 정답 표시가 잘못됨 |
| 2026-12-26 | curl 범주 `httpie` → `http` | HTTPie CLI의 실제 명령어는 `http`/`https`이지 `httpie`가 아님. 실제 명령 형식이 아니어서 수정 |
| 2026-12-26 | ssh 범주 `ssh-add -P -p` → `ssh-keygen -p -P -N` | 명령줄에서 기존·새 암호를 주는 올바른 형식은 `ssh-keygen -p -P old -N new`. 실제 명령 형식이 아니어서 수정 |
