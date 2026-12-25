import { describe, it, expect } from 'vitest';
import { normalizeCommand, NORMALIZER_VERSION } from '../../src/normalize/index.js';

describe('normalizeCommand', () => {
  describe('기본 명령어', () => {
    it('단순 명령어', () => {
      const result = normalizeCommand('ls');
      expect(result.normalized).toBe('ls');
    });

    it('인자가 있는 명령어', () => {
      const result = normalizeCommand('ssh myserver');
      expect(result.normalized).toBe('ssh <ARG>');
    });

    it('경로 인자', () => {
      const result = normalizeCommand('cat ~/notes.txt');
      expect(result.normalized).toBe('cat <PATH>');
    });

    it('절대 경로', () => {
      const result = normalizeCommand('cat /etc/hosts');
      expect(result.normalized).toBe('cat <PATH>');
    });

    it('상대 경로', () => {
      const result = normalizeCommand('cat ./config.json');
      expect(result.normalized).toBe('cat <PATH>');
    });

    it('확장자가 있는 파일', () => {
      const result = normalizeCommand('node app.js');
      expect(result.normalized).toBe('node <PATH>');
    });
  });

  describe('옵션 처리', () => {
    it('짧은 옵션', () => {
      const result = normalizeCommand('ls -la');
      expect(result.normalized).toBe('ls -la');
    });

    it('긴 옵션', () => {
      const result = normalizeCommand('git commit --amend');
      expect(result.normalized).toBe('git commit --amend');
    });

    it('긴 옵션에 값', () => {
      const result = normalizeCommand('--config=prod.json');
      expect(result.normalized).toBe('--config=<ARG>');
    });

    it('짧은 옵션에 숫자 값', () => {
      const result = normalizeCommand('docker run -p8080:80 nginx');
      expect(result.normalized).toBe('docker run -p<ARG> <ARG>');
    });

    it('옵션 묶음 (-xzvf)', () => {
      const result = normalizeCommand('tar -xzvf archive.tar.gz');
      expect(result.normalized).toBe('tar -xzvf <PATH>');
    });

    it('[MASKED] 값이 붙은 옵션', () => {
      const result = normalizeCommand('mysql -u root -p[MASKED]');
      expect(result.normalized).toBe('mysql -u <ARG> -p<ARG>');
    });

    it('-D 옵션 (Java/Maven 스타일)', () => {
      const result = normalizeCommand('java -Dspring.profiles.active=prod -jar app.jar');
      expect(result.normalized).toBe('java -D<ARG> -jar <PATH>');
    });
  });

  describe('파이프라인 및 연결자', () => {
    it('파이프', () => {
      const result = normalizeCommand('cat file.txt | grep pattern');
      expect(result.normalized).toBe('cat <PATH> | grep <ARG>');
      expect(result.commands.length).toBe(2);
    });

    it('AND 연결', () => {
      const result = normalizeCommand('mkdir dir && cd dir');
      expect(result.normalized).toBe('mkdir <ARG> && cd <ARG>');
    });

    it('OR 연결', () => {
      const result = normalizeCommand('test -f file || echo missing');
      expect(result.normalized).toBe('test -f <ARG> || echo <ARG>');
    });

    it('세미콜론', () => {
      const result = normalizeCommand('echo hello; echo world');
      expect(result.normalized).toBe('echo <ARG> ; echo <ARG>');
    });

    it('따옴표 안의 파이프는 나누지 않음', () => {
      const result = normalizeCommand('git commit -m "fix | bug"');
      expect(result.normalized).toBe('git commit -m <ARG>');
      expect(result.commands.length).toBe(1);
    });
  });

  describe('리다이렉션', () => {
    it('출력 리다이렉션', () => {
      const result = normalizeCommand('echo hello > out.txt');
      expect(result.normalized).toBe('echo <ARG> > <PATH>');
    });

    it('입력 리다이렉션', () => {
      const result = normalizeCommand('wc -l < input.txt');
      expect(result.normalized).toBe('wc -l < <PATH>');
    });

    it('복합 리다이렉션', () => {
      const result = normalizeCommand('cd $HOME && ls *.js > out.txt');
      expect(result.normalized).toBe('cd <ARG> && ls <PATH> > <PATH>');
    });
  });

  describe('환경 변수 및 접두사', () => {
    it('환경 변수 지정', () => {
      const result = normalizeCommand('NODE_ENV=prod npm start');
      expect(result.normalized).toBe('npm start');
    });

    it('sudo', () => {
      const result = normalizeCommand('sudo npm install');
      expect(result.normalized).toBe('npm install');
    });

    it('sudo -u 사용자', () => {
      const result = normalizeCommand('sudo -u deploy npm start');
      expect(result.normalized).toBe('npm start');
    });

    it('sudo -E 옵션', () => {
      const result = normalizeCommand('sudo -E npm start');
      expect(result.normalized).toBe('npm start');
    });

    it('time', () => {
      const result = normalizeCommand('time npm test');
      expect(result.normalized).toBe('npm test');
    });

    it('nohup', () => {
      const result = normalizeCommand('nohup node server.js &');
      expect(result.normalized).toBe('node <PATH>');
    });

    it('env', () => {
      const result = normalizeCommand('env VAR=value npm start');
      expect(result.normalized).toBe('npm start');
    });

    it('환경 변수 참조', () => {
      const result = normalizeCommand('cd $HOME');
      expect(result.normalized).toBe('cd <ARG>');
    });
  });

  describe('서브커맨드', () => {
    it('git commit', () => {
      const result = normalizeCommand('git commit -m "message"');
      expect(result.normalized).toBe('git commit -m <ARG>');
      expect(result.commands[0].subcommands).toEqual(['commit']);
    });

    it('git stash pop', () => {
      const result = normalizeCommand('git stash pop');
      expect(result.normalized).toBe('git stash pop');
      expect(result.commands[0].subcommands).toEqual(['stash', 'pop']);
    });

    it('docker compose up', () => {
      const result = normalizeCommand('docker compose -f dev.yml up -d');
      expect(result.normalized).toBe('docker compose -f <PATH> up -d');
      expect(result.commands[0].subcommands).toEqual(['compose', 'up']);
    });

    it('docker run (이미지는 가림)', () => {
      const result = normalizeCommand('docker run -p8080:80 nginx');
      expect(result.normalized).toBe('docker run -p<ARG> <ARG>');
    });

    it('kubectl get pods', () => {
      const result = normalizeCommand('kubectl get pods -n kube-system');
      expect(result.normalized).toBe('kubectl get pods -n <ARG>');
      expect(result.commands[0].subcommands).toEqual(['get', 'pods']);
    });

    it('npm run (알려진 스크립트)', () => {
      const result = normalizeCommand('npm run dev');
      expect(result.normalized).toBe('npm run dev');
    });

    it('npm run (알려지지 않은 스크립트)', () => {
      const result = normalizeCommand('npm run my-secret-script');
      expect(result.normalized).toBe('npm run <ARG>');
    });

    it('gh pr create', () => {
      const result = normalizeCommand('gh pr create --title "x"');
      expect(result.normalized).toBe('gh pr create --title <ARG>');
    });

    it('aws s3 cp', () => {
      const result = normalizeCommand('aws s3 cp file.txt s3://bucket/');
      expect(result.normalized).toBe('aws s3 cp <PATH> <ARG>');
      expect(result.commands[0].subcommands).toEqual(['s3', 'cp']);
    });
  });

  describe('알려진 경로 명령어', () => {
    it('./gradlew bootRun', () => {
      const result = normalizeCommand('./gradlew bootRun');
      expect(result.normalized).toBe('./gradlew bootRun');
      expect(result.commands[0].name).toBe('./gradlew');
      expect(result.commands[0].subcommands).toEqual(['bootRun']);
    });

    it('./mvnw package', () => {
      const result = normalizeCommand('./mvnw clean package');
      expect(result.normalized).toBe('./mvnw clean package');
    });

    it('알려지지 않은 경로 명령어', () => {
      const result = normalizeCommand('./deploy-prod.sh');
      expect(result.normalized).toBe('<PATH>');
    });

    it('절대 경로 명령어', () => {
      const result = normalizeCommand('/usr/local/bin/tool arg');
      expect(result.normalized).toBe('<PATH>');
    });
  });

  describe('glob 패턴', () => {
    it('*.js', () => {
      const result = normalizeCommand('ls *.js');
      expect(result.normalized).toBe('ls <PATH>');
    });

    it('**/*.ts', () => {
      const result = normalizeCommand('rm -rf **/*.test.ts');
      expect(result.normalized).toBe('rm -rf <PATH>');
    });
  });

  describe('docs/card.md 예시', () => {
    it('git add → git commit → git push 묶음', () => {
      const add = normalizeCommand('git add .');
      const commit = normalizeCommand('git commit -m "fix"');
      const push = normalizeCommand('git push origin main');

      expect(add.normalized).toBe('git add <PATH>');
      expect(commit.normalized).toBe('git commit -m <ARG>');
      expect(push.normalized).toBe('git push <ARG> <ARG>');
    });

    it('docker compose -f <PATH> up -d', () => {
      const result = normalizeCommand('docker compose -f docker-compose.dev.yml up -d');
      expect(result.normalized).toBe('docker compose -f <PATH> up -d');
    });
  });

  describe('엣지 케이스', () => {
    it('빈 명령어', () => {
      const result = normalizeCommand('');
      expect(result.normalized).toBe('');
      expect(result.commands.length).toBe(0);
    });

    it('환경 변수만', () => {
      const result = normalizeCommand('VAR=value');
      expect(result.normalized).toBe('');
    });

    it('[MASKED]가 패턴으로 해석되지 않음', () => {
      const result = normalizeCommand('echo [MASKED]');
      expect(result.normalized).toBe('echo <ARG>');
      expect(result.normalized).not.toContain('[MASKED]');
    });

    it('복잡한 명령어', () => {
      const result = normalizeCommand('cd $HOME && ls *.js > out.txt');
      expect(result.normalized).toBe('cd <ARG> && ls <PATH> > <PATH>');
    });
  });

  describe('버전', () => {
    it('NORMALIZER_VERSION이 정의됨', () => {
      expect(NORMALIZER_VERSION).toBe(1);
    });
  });
});
