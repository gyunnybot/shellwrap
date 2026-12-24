---
name: deploy
description: 서버를 배포합니다. 테스트, Docker 빌드, EC2 배포, 헬스체크까지 순서대로 진행합니다.
disable-model-invocation: true
---

# 서버 배포

서버를 프로덕션 환경에 배포합니다.

## 절차

1. **테스트 실행**
   ```bash
   cd server && ./gradlew build
   ```
   - 테스트가 실패하면 배포를 중단합니다.

2. **Docker 이미지 빌드**
   ```bash
   # TODO(9일 차): Dockerfile 경로와 이미지 태그 확정
   docker build -t TODO:tag server/
   ```

3. **이미지 푸시**
   ```bash
   # TODO(9일 차): 컨테이너 레지스트리 주소 확정
   docker push TODO:tag
   ```

4. **EC2 배포**
   ```bash
   # TODO(9일 차): EC2 접속 정보와 배포 명령 확정
   ssh TODO "docker pull TODO:tag && docker-compose up -d"
   ```

5. **정상 동작 확인**
   ```bash
   # TODO(9일 차): 프로덕션 도메인 확정
   curl https://TODO/actuator/health
   ```
   - `{"status":"UP"}`이 나오면 배포 성공입니다.
   - 실패하면 롤백 절차를 안내합니다.

## 주의사항

- 배포 전 반드시 테스트를 통과해야 합니다.
- 배포 환경 설정은 9일 차에 확정됩니다.
- TODO로 표시된 항목은 지어내지 말고 그대로 둡니다.
