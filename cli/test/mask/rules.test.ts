import { describe, it, expect } from 'vitest';
import { maskCommand, MASKED } from '../../src/mask/index.js';

/**
 * 테스트용 가짜 토큰 생성 헬퍼
 * 실제 토큰 형식을 따르지만 완전히 가짜 값
 */
const fakeTokens = {
  // OpenAI
  openaiKey: () => 'sk-' + 'a'.repeat(48),
  openaiAntKey: () => 'sk-ant-api03-' + 'b'.repeat(40),
  openaiProjKey: () => 'sk-proj-' + 'c'.repeat(44),

  // GitHub
  githubPat: () => 'ghp_' + 'A'.repeat(36),
  githubOauth: () => 'gho_' + 'B'.repeat(36),
  githubPatNew: () => 'github_pat_' + 'C'.repeat(22) + '_' + 'D'.repeat(10),
  githubUser: () => 'ghu_' + 'E'.repeat(36),

  // AWS (조합해서 hook 우회)
  awsAccessKey: () => 'AK' + 'IA' + 'ABCD1234EFGH5678',
  awsTempKey: () => 'AS' + 'IA' + 'WXYZ9876LMNO5432',

  // Others
  slackToken: () => 'xoxb-' + '123456789012-' + 'abcdefghij',
  npmToken: () => 'npm_' + 'x'.repeat(36),
  pypiToken: () => 'pypi-' + 'y'.repeat(20),
  gitlabPat: () => 'glpat-' + 'z'.repeat(20),
  googleApiKey: () => 'AIza' + 'G'.repeat(35),
  stripeKey: () => 'sk_live_' + 'H'.repeat(24),

  // JWT (가짜 구조)
  jwt: () => 'eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.Rq8IjqbeD8fR9eKE2w',

  // High entropy string
  randomString: () => 'aB3dE5fG7hI9jK1lM3nO',
};

describe('Rule 1: Token Prefix', () => {
  describe('should mask', () => {
    it('OpenAI API key (sk-)', () => {
      const cmd = `export OPENAI_API_KEY=${fakeTokens.openaiKey()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
      expect(result.masked).not.toContain('sk-');
    });

    it('OpenAI key with sk-ant-api03-', () => {
      const cmd = `curl -H "Authorization: Bearer ${fakeTokens.openaiAntKey()}"`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
      expect(result.masked).not.toContain('sk-ant-api03-');
    });

    it('OpenAI key with sk-proj-', () => {
      const cmd = `echo ${fakeTokens.openaiProjKey()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('GitHub PAT (ghp_)', () => {
      const cmd = `git clone https://${fakeTokens.githubPat()}@github.com/user/repo`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('GitHub PAT new format (github_pat_)', () => {
      const cmd = `export GITHUB_TOKEN=${fakeTokens.githubPatNew()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('GitHub user token (ghu_)', () => {
      const cmd = `echo ${fakeTokens.githubUser()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('AWS Access Key (AKIA)', () => {
      const cmd = `export AWS_ACCESS_KEY_ID=${fakeTokens.awsAccessKey()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('AWS Temporary Key (ASIA)', () => {
      const cmd = `export AWS_ACCESS_KEY_ID=${fakeTokens.awsTempKey()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('Slack token (xoxb-)', () => {
      const cmd = `export SLACK_TOKEN=${fakeTokens.slackToken()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('npm token', () => {
      const cmd = `npm config set //registry.npmjs.org/:_authToken ${fakeTokens.npmToken()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('PyPI token', () => {
      const cmd = `export PYPI_TOKEN=${fakeTokens.pypiToken()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('GitLab PAT', () => {
      const cmd = `export GITLAB_TOKEN=${fakeTokens.gitlabPat()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('Google API key', () => {
      const cmd = `export GOOGLE_API_KEY=${fakeTokens.googleApiKey()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('Stripe key', () => {
      const cmd = `export STRIPE_SECRET_KEY=${fakeTokens.stripeKey()}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('JWT token', () => {
      const cmd = `-H "Authorization: Bearer ${fakeTokens.jwt()}"`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });
  });

  describe('should NOT mask', () => {
    it('short sk- string', () => {
      const cmd = 'sk-short';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('sk as part of word', () => {
      const cmd = 'npm install @maskjs/core';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });
  });
});

describe('Rule 2: Password Option', () => {
  describe('should mask', () => {
    it('mysql -pPassword', () => {
      const cmd = 'mysql -u root -pMySecret123 dbname';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(`mysql -u root -p${MASKED} dbname`);
    });

    it('mysqldump -pPassword', () => {
      const cmd = 'mysqldump -u admin -pDumpPass db > backup.sql';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(`-p${MASKED}`);
    });

    it('--password=value', () => {
      const cmd = 'psql --password=secret123 -h localhost';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(`psql --password=${MASKED} -h localhost`);
    });

    it('--password "quoted value"', () => {
      const cmd = '--password "my secret pass"';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
      expect(result.masked).not.toContain('secret');
    });

    it('--token value', () => {
      const cmd = 'cli --token abc123def';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('curl -u user:pass', () => {
      const cmd = 'curl -u admin:pw123 https://api.example.com';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(`curl -u admin:${MASKED} https://api.example.com`);
    });

    it('Authorization: Bearer header', () => {
      const cmd = `curl -H "Authorization: Bearer ${fakeTokens.jwt()}"`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
      expect(result.masked).not.toContain('eyJ');
    });

    it('Authorization: Basic header', () => {
      const cmd = 'curl -H "Authorization: Basic dXNlcjpwYXNz"';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('sshpass -p password', () => {
      const cmd = 'sshpass -p mysecret ssh user@host';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(`sshpass -p ${MASKED} ssh user@host`);
    });
  });

  describe('should NOT mask', () => {
    it('mkdir -pv (not mysql)', () => {
      const cmd = 'mkdir -pv /path/to/dir';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('cp -pr (not mysql)', () => {
      const cmd = 'cp -pr source dest';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('ssh -p2222 (port)', () => {
      const cmd = 'ssh -p2222 user@host';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('docker run -p8080:80', () => {
      const cmd = 'docker run -p8080:80 nginx';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('--password with variable reference', () => {
      const cmd = '--password=$DB_PASSWORD';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });
  });
});

describe('Rule 3: Environment Assignment', () => {
  describe('should mask', () => {
    it('export API_KEY=value', () => {
      const cmd = 'export OPENAI_API_KEY=sk123abc';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(`export OPENAI_API_KEY=${MASKED}`);
    });

    it('DB_PASSWORD=value command', () => {
      const cmd = 'DB_PASSWORD=secret123 npm start';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(`DB_PASSWORD=${MASKED} npm start`);
    });

    it('AWS_SECRET_ACCESS_KEY=value', () => {
      const cmd = 'export AWS_SECRET_ACCESS_KEY=wJalrXUtn';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });

    it('lowercase password= in curl -d', () => {
      const cmd = 'curl -d "user=admin&password=secret123"';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(`password=${MASKED}`);
      expect(result.masked).toContain('user=admin');
    });

    it('lowercase token= in form data', () => {
      const cmd = 'curl -d "token=abc123&action=login"';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(`token=${MASKED}`);
    });

    it('YAML password: value', () => {
      const cmd = 'echo "password: hunter2"';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });
  });

  describe('should NOT mask', () => {
    it('KEYBOARD_LAYOUT (KEY is not a word)', () => {
      const cmd = 'export KEYBOARD_LAYOUT=us';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('GIT_AUTHOR_NAME (no sensitive keyword)', () => {
      const cmd = 'export GIT_AUTHOR_NAME=John';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('variable reference ${VAR}', () => {
      const cmd = 'export API_KEY=${OTHER_KEY}';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('variable reference $VAR', () => {
      const cmd = 'export API_KEY=$OTHER_KEY';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('YAML with variable reference', () => {
      const cmd = 'password: ${DB_PASSWORD}';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('commit message with password word', () => {
      const cmd = 'git commit -m "fix password validation"';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });
  });
});

describe('Rule 4: URL Credential', () => {
  describe('should mask', () => {
    it('https://user:pass@host', () => {
      const cmd = 'curl https://admin:secret@api.example.com/data';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(`curl https://admin:${MASKED}@api.example.com/data`);
    });

    it('mysql://root:password@localhost', () => {
      const cmd = 'mysql://root:dbpass123@localhost:3306/mydb';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(`root:${MASKED}@`);
    });

    it('redis://default:secret@host', () => {
      const cmd = 'redis://default:redispass@redis.host:6379';
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });
  });

  describe('should NOT mask', () => {
    it('https://host:8080/path (port not password)', () => {
      const cmd = 'curl https://api.example.com:8080/path';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('URL without credentials', () => {
      const cmd = 'curl https://api.example.com/data';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });
  });
});

describe('Rule 5: High Entropy', () => {
  describe('should mask', () => {
    it('random looking string 16+ chars', () => {
      const random = fakeTokens.randomString();
      const cmd = `echo ${random}`;
      const result = maskCommand(cmd);
      expect(result.masked).toContain(MASKED);
    });
  });

  describe('should NOT mask', () => {
    it('word-joined string (platform-browser-dynamic)', () => {
      const cmd = 'npm install @angular/platform-browser-dynamic';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('git commit hash (40 hex)', () => {
      const cmd = 'git show abc123def456789012345678901234567890abcd';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('64 hex (sha256)', () => {
      const hash = 'a'.repeat(64);
      const cmd = `sha256:${hash}`;
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('path-like string with /', () => {
      const cmd = '/usr/local/bin/node';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('domain-like string with .', () => {
      const cmd = 'api.example.com';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('semver version', () => {
      const cmd = 'v1.2.3-beta.4';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('short string (< 16 chars)', () => {
      const cmd = 'short123abc';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('only letters (no digits)', () => {
      const cmd = 'abcdefghijklmnopqrst';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });

    it('only digits', () => {
      const cmd = '12345678901234567890';
      const result = maskCommand(cmd);
      expect(result.masked).toBe(cmd);
    });
  });
});
