# ShellWrap

개발자의 셸 히스토리를 분석해 "터미널판 스포티파이 연말결산" 카드를 보여주는 서비스다.
전체 기획과 카드 명세는 아래 문서를 따른다.

@docs/planning.md
@docs/card.md
@docs/design.md
@docs/cli-design.md
@docs/masking-rules.md
@docs/api-spec.md
@docs/server-design.md

## 저장소 구조

하나의 저장소에 세 덩어리가 폴더로 나뉘어 있다.

| 폴더 | 내용 | 실행 위치 |
| --- | --- | --- |
| `server/` | 분석 서버 (Spring Boot) | AWS EC2 |
| `cli/` | 사용자 컴퓨터에서 도는 CLI 프로그램 (Node.js + TypeScript) | 사용자 컴퓨터, npm 배포 |
| `web/` | 결산 카드 웹사이트 (Next.js) | Vercel |
| `docs/` | 기획서, 카드 명세, 디자인 규칙 | - |

작업할 때는 해당 폴더 안에서 명령을 실행한다. 예: 서버 빌드는 `cd server && ./gradlew build`

## 서버 기술 스택

- Java, Spring Boot, Spring Data JPA, MySQL(RDS)
- Docker, GitHub Actions, AWS EC2

## 작업 원칙

- 반복 작업 찾기와 민감 정보 가리기는 핵심 로직이다. 코드를 바로 작성하지 말고, 먼저 설계안과 그 이유를 설명한 뒤 확인을 받는다.
- 카드에 들어가는 값은 `docs/card.md`에 정의된 것만 쓴다. 명령어 기록에서 계산할 수 없는 값을 만들지 않는다.
- 새 기능에는 테스트를 함께 작성한다.
- 서버는 원본 명령어 기록이나 비밀 정보를 로그로 남기지 않는다.
- 비밀번호, 접속 정보는 코드나 설정 파일에 직접 쓰지 않고 환경 변수로 받는다.

## Hook과 Skill

### Hook (자동 실행)
- **수정 후 자동 검사**: `server/*.java` 파일 수정 시 컴파일 검사, `cli/*.ts` 파일 수정 시 타입 검사
- **위험 명령 차단**: `rm -rf /`, `git push --force`, `git reset --hard`, SQL DROP/TRUNCATE, `docker rm shellwrap-mysql` 차단
- **비밀 정보 유출 방지**: `git commit` 시 API 키, 비밀번호 패턴, `.env` 파일 검사

### Skill (수동 호출)
- `/dev-log`: 오늘 날짜의 개발 일지 작성
- `/add-card`: 결산 카드 추가/수정 절차
- `/add-masking-rule`: CLI 마스킹 규칙 추가 절차
- `/deploy`: 서버 배포 절차
