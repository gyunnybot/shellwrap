import { describe, it, expect } from 'vitest';
import { maskCommand, MASKED } from '../../src/mask/index.js';

/**
 * 탐지율/오탐률 측정 테스트
 *
 * 가려야 하는 케이스와 가리면 안 되는 케이스를 분리하여
 * 전체 탐지율과 오탐률을 계산한다.
 */

/** 가려야 하는 명령어 (true positive 케이스) */
const SHOULD_MASK = [
  // Rule 1: Token prefix
  { cmd: () => `export KEY=sk-${'a'.repeat(48)}`, rule: 'token-prefix', desc: 'OpenAI key' },
  { cmd: () => `echo sk-ant-api03-${'b'.repeat(40)}`, rule: 'token-prefix', desc: 'OpenAI ant key' },
  { cmd: () => `export T=sk-proj-${'c'.repeat(44)}`, rule: 'token-prefix', desc: 'OpenAI proj key' },
  { cmd: () => `git clone https://ghp_${'A'.repeat(36)}@github.com/r`, rule: 'token-prefix', desc: 'GitHub PAT' },
  { cmd: () => `export GITHUB_TOKEN=github_pat_${'C'.repeat(32)}`, rule: 'token-prefix', desc: 'GitHub PAT new' },
  { cmd: () => `export T=ghu_${'E'.repeat(36)}`, rule: 'token-prefix', desc: 'GitHub user token' },
  { cmd: () => `export AWS_KEY=${'AK' + 'IA' + 'ABCD1234EFGH5678'}`, rule: 'token-prefix', desc: 'AWS key' },
  { cmd: () => `export AWS_KEY=${'AS' + 'IA' + 'WXYZ9876LMNO5432'}`, rule: 'token-prefix', desc: 'AWS temp key' },
  { cmd: () => `export SLACK=xoxb-123-${'a'.repeat(20)}`, rule: 'token-prefix', desc: 'Slack token' },
  { cmd: () => `export NPM=npm_${'x'.repeat(36)}`, rule: 'token-prefix', desc: 'npm token' },
  { cmd: () => `export PYPI=pypi-${'y'.repeat(20)}`, rule: 'token-prefix', desc: 'PyPI token' },
  { cmd: () => `export GL=glpat-${'z'.repeat(20)}`, rule: 'token-prefix', desc: 'GitLab PAT' },
  { cmd: () => `export GOOGLE=AIza${'G'.repeat(35)}`, rule: 'token-prefix', desc: 'Google API key' },
  { cmd: () => `export STRIPE=sk_live_${'H'.repeat(24)}`, rule: 'token-prefix', desc: 'Stripe key' },
  { cmd: () => 'curl -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.Rq8IjqbeD8fR9eKE2w"', rule: 'token-prefix', desc: 'JWT' },

  // Rule 2: Password option
  { cmd: () => 'mysql -u root -pMySecretPwd', rule: 'password-option', desc: 'mysql -p' },
  { cmd: () => 'mysql -p"realpass" database', rule: 'password-option', desc: 'mysql -p quoted' },
  { cmd: () => 'mysqldump -pDumpPass db > bak.sql', rule: 'password-option', desc: 'mysqldump -p' },
  { cmd: () => 'cmd --password=secret123', rule: 'password-option', desc: '--password=' },
  { cmd: () => 'cmd --password "my secret"', rule: 'password-option', desc: '--password "quoted"' },
  { cmd: () => 'cmd --token abc123', rule: 'password-option', desc: '--token' },
  { cmd: () => 'curl -u admin:pw123 https://api.ex.com', rule: 'password-option', desc: 'curl -u' },
  { cmd: () => 'curl -H "Authorization: Bearer tokenval"', rule: 'password-option', desc: 'Auth Bearer' },
  { cmd: () => 'curl -H "Authorization: Basic dXNlcjpwYXNz"', rule: 'password-option', desc: 'Auth Basic' },
  { cmd: () => 'sshpass -p mysecret ssh host', rule: 'password-option', desc: 'sshpass -p' },

  // Rule 3: Environment assignment
  { cmd: () => 'export OPENAI_API_KEY=val123', rule: 'env-assignment', desc: 'API_KEY=' },
  { cmd: () => 'DB_PASSWORD=secret npm start', rule: 'env-assignment', desc: 'PASSWORD=' },
  { cmd: () => 'export AUTH_TOKEN=xyz', rule: 'env-assignment', desc: 'TOKEN=' },
  { cmd: () => 'curl -d "password=secret123"', rule: 'env-assignment', desc: 'password= form' },
  { cmd: () => 'curl -d "user=a&password=secret"', rule: 'env-assignment', desc: 'password= in query' },
  { cmd: () => 'curl -d "token=abc123"', rule: 'env-assignment', desc: 'token= form' },

  // Rule 4: URL credential
  { cmd: () => 'curl https://user:pass@ex.com', rule: 'url-credential', desc: 'https user:pass@' },
  { cmd: () => 'mysql://root:dbpass@localhost', rule: 'url-credential', desc: 'mysql://' },
  { cmd: () => 'redis://default:secret@host', rule: 'url-credential', desc: 'redis://' },

  // Rule 5: High entropy
  { cmd: () => `echo ${'aB3cD5eF7gH9iJ1kL3mN'.slice(0, 20)}`, rule: 'high-entropy', desc: 'random string' },
];

/** 가리면 안 되는 명령어 (false positive 케이스) */
const SHOULD_NOT_MASK = [
  // Rule 1 safe
  { cmd: 'npm install @maskjs/core', desc: 'package name with sk' },
  { cmd: 'echo sk-short', desc: 'short sk- string' },

  // Rule 2 safe
  { cmd: 'mkdir -pv /path/to/dir', desc: 'mkdir -pv' },
  { cmd: 'cp -pr source dest', desc: 'cp -pr' },
  { cmd: 'ssh -p2222 user@host', desc: 'ssh -p port' },
  { cmd: 'docker run -p8080:80 nginx', desc: 'docker -p port' },
  { cmd: '--password=$DB_PASSWORD', desc: 'password var ref' },
  { cmd: 'pg_dump -p 5432 db', desc: 'pg_dump -p port' },
  // 변수 참조 (따옴표 포함)
  { cmd: 'mysql -p"$MYSQL_PASSWORD" database', desc: 'mysql -p quoted var ref' },
  { cmd: 'mysql -p$MYSQL_PASSWORD database', desc: 'mysql -p var ref' },
  { cmd: 'curl -H "Authorization: Bearer $TOKEN" https://api.example.com', desc: 'Auth Bearer var ref' },
  { cmd: 'curl -H "Authorization: Bearer ${TOKEN}" https://api.example.com', desc: 'Auth Bearer ${} var ref' },
  { cmd: '--password="$PW"', desc: '--password quoted var ref' },
  { cmd: 'curl -u admin:$PW https://example.com', desc: 'curl -u var ref' },

  // Rule 3 safe
  { cmd: 'export KEYBOARD_LAYOUT=us', desc: 'KEYBOARD not KEY' },
  { cmd: 'export GIT_AUTHOR_NAME=John', desc: 'no sensitive keyword' },
  { cmd: 'export API_KEY=${OTHER_KEY}', desc: 'var reference ${}' },
  { cmd: 'export API_KEY=$OTHER_KEY', desc: 'var reference $' },
  { cmd: 'git commit -m "fix password validation"', desc: 'password in message' },
  { cmd: 'password: ${DB_PASSWORD}', desc: 'YAML var reference' },
  { cmd: 'export PATH=$PATH:/usr/local/bin', desc: 'PATH variable' },

  // Rule 4 safe
  { cmd: 'curl https://api.example.com:8080/path', desc: 'URL with port' },
  { cmd: 'curl https://example.com/path', desc: 'URL no creds' },

  // Rule 5 safe
  { cmd: 'npm install @angular/platform-browser-dynamic', desc: 'word-joined' },
  { cmd: 'git show abc123def456789012345678901234567890abcd', desc: 'git hash 40' },
  { cmd: `sha256:${'a'.repeat(64)}`, desc: 'sha256 digest' },
  { cmd: '/usr/local/bin/node', desc: 'file path' },
  { cmd: 'api.example.com', desc: 'domain name' },
  { cmd: 'v1.2.3-beta.4', desc: 'semver' },
  { cmd: 'short123', desc: 'short string' },
  { cmd: 'abcdefghijklmnopqrst', desc: 'only letters' },
  { cmd: '12345678901234567890', desc: 'only digits' },
];

describe('Detection Rate Measurement', () => {
  it('should correctly mask all SHOULD_MASK cases', () => {
    const results = SHOULD_MASK.map((testCase) => {
      const cmd = testCase.cmd();
      const result = maskCommand(cmd);
      const masked = result.masked.includes(MASKED);
      return { ...testCase, cmd, masked, result };
    });

    const passed = results.filter((r) => r.masked);
    const failed = results.filter((r) => !r.masked);

    // 실패한 케이스 출력
    if (failed.length > 0) {
      console.log('\n=== SHOULD_MASK but not masked ===');
      failed.forEach((f) => {
        console.log(`  [${f.rule}] ${f.desc}`);
        console.log(`    cmd: ${f.cmd}`);
        console.log(`    out: ${f.result.masked}`);
      });
    }

    const detectionRate = (passed.length / results.length) * 100;
    console.log(`\nDetection Rate: ${passed.length}/${results.length} (${detectionRate.toFixed(1)}%)`);

    expect(passed.length).toBe(results.length);
  });

  it('should NOT mask any SHOULD_NOT_MASK cases', () => {
    const results = SHOULD_NOT_MASK.map((testCase) => {
      const result = maskCommand(testCase.cmd);
      const masked = result.masked.includes(MASKED);
      return { ...testCase, masked, result };
    });

    const passed = results.filter((r) => !r.masked); // 가리지 않아야 통과
    const failed = results.filter((r) => r.masked); // 가리면 오탐

    // 오탐 케이스 출력
    if (failed.length > 0) {
      console.log('\n=== SHOULD_NOT_MASK but masked (false positive) ===');
      failed.forEach((f) => {
        console.log(`  ${f.desc}`);
        console.log(`    cmd: ${f.cmd}`);
        console.log(`    out: ${f.result.masked}`);
        console.log(`    matches: ${f.result.matches.map((m) => m.rule).join(', ')}`);
      });
    }

    const falsePositiveRate = (failed.length / results.length) * 100;
    console.log(`\nFalse Positive Rate: ${failed.length}/${results.length} (${falsePositiveRate.toFixed(1)}%)`);

    expect(failed.length).toBe(0);
  });

  it('summary: detection rate and false positive rate', () => {
    const shouldMaskResults = SHOULD_MASK.map((tc) => {
      const cmd = tc.cmd();
      return maskCommand(cmd).masked.includes(MASKED);
    });
    const shouldNotMaskResults = SHOULD_NOT_MASK.map((tc) => {
      return maskCommand(tc.cmd).masked.includes(MASKED);
    });

    const truePositive = shouldMaskResults.filter(Boolean).length;
    const falseNegative = shouldMaskResults.filter((x) => !x).length;
    const falsePositive = shouldNotMaskResults.filter(Boolean).length;
    const trueNegative = shouldNotMaskResults.filter((x) => !x).length;

    const detectionRate = (truePositive / SHOULD_MASK.length) * 100;
    const falsePositiveRate = (falsePositive / SHOULD_NOT_MASK.length) * 100;

    console.log('\n========================================');
    console.log('         MASKING RULE METRICS          ');
    console.log('========================================');
    console.log(`True Positive:  ${truePositive}/${SHOULD_MASK.length}`);
    console.log(`False Negative: ${falseNegative}/${SHOULD_MASK.length}`);
    console.log(`True Negative:  ${trueNegative}/${SHOULD_NOT_MASK.length}`);
    console.log(`False Positive: ${falsePositive}/${SHOULD_NOT_MASK.length}`);
    console.log('----------------------------------------');
    console.log(`Detection Rate:     ${detectionRate.toFixed(1)}%`);
    console.log(`False Positive Rate: ${falsePositiveRate.toFixed(1)}%`);
    console.log('========================================\n');

    expect(detectionRate).toBe(100);
    expect(falsePositiveRate).toBe(0);
  });
});
