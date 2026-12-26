/**
 * 규칙 2: 비밀번호 옵션
 *
 * CLI 옵션으로 전달되는 비밀번호/토큰을 가린다.
 * - mysql -pPassword (mysql류 명령에서만)
 * - --password=value, --password value
 * - --token=value, --token value
 * - curl -u user:pass, http/https -a user:pass
 * - Authorization: Bearer/Basic 헤더
 * - sshpass -p value
 * - redis-cli -a / mongo -p / cqlsh -p / az login -p
 * - docker/podman login -p
 * - openssl -passin/-passout pass:value
 * - gpg --passphrase value
 * - htpasswd -b user password
 * - keytool/jarsigner -storepass/-keypass
 * - ssh-keygen -N/-P
 */

import type { MaskRule, MaskRuleResult } from '../types.js';
import { MASKED } from '../types.js';

/** mysql류 명령어 */
const MYSQL_COMMANDS = /(?:^|[\s;|&])(?:mysql|mysqldump|mysqladmin|mariadb)\s/;

/** -p 옵션이 비밀번호를 의미하는 명령어들 (G) */
const P_PASSWORD_COMMANDS = /(?:^|[\s;|&])(?:redis-cli|mongo|mongosh|cqlsh|login|passwd|chpasswd)\s/;

/** az login 명령어 (별도 처리) */
const AZ_LOGIN_PATTERN = /(?:^|[\s;|&])az\s+login\s/;

/** docker/podman login 명령어 */
const CONTAINER_LOGIN_COMMANDS = /(?:^|[\s;|&])(?:docker|podman)\s+login\s/;

/** htpasswd 명령어 */
const HTPASSWD_PATTERN = /(?:^|[\s;|&])htpasswd\s/;

/** keytool/jarsigner 명령어 */
const JAVA_KEYSTORE_COMMANDS = /(?:^|[\s;|&])(?:keytool|jarsigner)\s/;

/** ssh-keygen 명령어 */
const SSH_KEYGEN_PATTERN = /(?:^|[\s;|&])ssh-keygen\s/;

/** HTTPie 명령어 (http/https) */
const HTTPIE_PATTERN = /(?:^|[\s;|&])https?\s/;

/** sqlplus 명령어 (Oracle) */
const SQLPLUS_PATTERN = /(?:^|[\s;|&])sqlplus\s/;

/** kubectl 명령어 */
const KUBECTL_PATTERN = /(?:^|[\s;|&])kubectl\s/;

/** helm 명령어 */
const HELM_PATTERN = /(?:^|[\s;|&])helm\s/;

/** aws 명령어 */
const AWS_PATTERN = /(?:^|[\s;|&])aws\s/;

/** Maven 명령어 */
const MVN_PATTERN = /(?:^|[\s;|&])mvn\s/;

/** Gradle 명령어 */
const GRADLE_PATTERN = /(?:^|[\s;|&])(?:gradle|\.\/gradlew)\s/;

/** poetry 명령어 */
const POETRY_PATTERN = /(?:^|[\s;|&])poetry\s/;

/** composer 명령어 */
const COMPOSER_PATTERN = /(?:^|[\s;|&])composer\s/;

/** nuget 명령어 */
const NUGET_PATTERN = /(?:^|[\s;|&])nuget\s/;

/** ansible 명령어 */
const ANSIBLE_PATTERN = /(?:^|[\s;|&])ansible(?:-playbook)?\s/;

import { isSensitiveKeyName } from '../sensitive-key.js';

/**
 * 값이 변수 참조인지 판단
 * 앞뒤 따옴표를 벗긴 뒤 $VAR 또는 ${VAR} 형태인지 확인
 */
function isVariableReference(value: string): boolean {
  let stripped = value;
  // 앞뒤 따옴표 벗기기
  if (
    (stripped.startsWith('"') && stripped.endsWith('"')) ||
    (stripped.startsWith("'") && stripped.endsWith("'"))
  ) {
    stripped = stripped.slice(1, -1);
  }
  // $VAR 또는 ${VAR} 형태인지 확인
  return /^\$\{?[A-Za-z_]/.test(stripped);
}

export const passwordOptionRule: MaskRule = {
  name: 'password-option',
  description: '비밀번호 옵션 (--password, -p, curl -u, Authorization)',

  apply(command: string): MaskRuleResult {
    let masked = command;
    const matches: MaskRuleResult['matches'] = [];

    // 1. mysql류 -p 붙여쓰기: mysql -pPassword
    // mysql, mysqldump, mysqladmin, mariadb 명령에서만
    if (MYSQL_COMMANDS.test(command)) {
      const mysqlPwPattern = /-p(?=[^\s-])([^\s]+)/g;
      let match;
      while ((match = mysqlPwPattern.exec(command)) !== null) {
        const fullMatch = match[0];
        const value = match[1];
        const start = match.index;
        const end = start + fullMatch.length;

        // 값이 변수 참조면 건너뜀
        if (isVariableReference(value)) continue;

        matches.push({
          matched: fullMatch,
          position: { start, end },
        });
      }
    }

    // 2. --password, --passwd, --token, --secret, --api-key, --apikey, --auth
    // 값이 = 또는 공백으로 구분, 따옴표 처리
    const optionPattern = /--(password|passwd|token|secret|api-key|apikey|auth)(?:=|\s+)(["']?)([^\s"']+|[^"]*|[^']*)\2/gi;
    let match;
    while ((match = optionPattern.exec(command)) !== null) {
      const fullMatch = match[0];
      const optionName = match[1];
      const quote = match[2];
      const value = match[3];

      // 값이 변수 참조면 건너뜀
      if (isVariableReference(value)) continue;

      const start = match.index;
      const end = start + fullMatch.length;

      matches.push({
        matched: fullMatch,
        position: { start, end },
      });
    }

    // 3. curl -u user:pass
    const curlUPattern = /\bcurl\b.*?-u\s+([^\s:]+):([^\s]+)/g;
    while ((match = curlUPattern.exec(command)) !== null) {
      const fullMatch = match[0];
      const user = match[1];
      const pass = match[2];

      // 비밀번호가 변수 참조면 건너뜀
      if (isVariableReference(pass)) continue;

      // user:pass 부분만 가림
      const colonIdx = fullMatch.lastIndexOf(':');
      const start = match.index + colonIdx + 1;
      const end = match.index + fullMatch.length;

      matches.push({
        matched: pass,
        position: { start, end },
      });
    }

    // 4. Authorization: Bearer/Basic 헤더
    // -H "Authorization: Bearer xxx" 또는 -H 'Authorization: Basic xxx'
    const authHeaderPattern = /(-H\s*["']?Authorization:\s*(?:Bearer|Basic)\s+)([^\s"']+)/gi;
    while ((match = authHeaderPattern.exec(command)) !== null) {
      const prefix = match[1];
      const token = match[2];

      // 토큰이 변수 참조면 건너뜀
      if (isVariableReference(token)) continue;

      const start = match.index + prefix.length;
      const end = start + token.length;

      matches.push({
        matched: token,
        position: { start, end },
      });
    }

    // 5. sshpass -p value (공백 있음)
    const sshpassPattern = /\bsshpass\s+-p\s+([^\s]+)/g;
    while ((match = sshpassPattern.exec(command)) !== null) {
      const fullMatch = match[0];
      const value = match[1];

      // 값이 변수 참조면 건너뜀
      if (isVariableReference(value)) continue;

      const start = match.index + fullMatch.length - value.length;
      const end = match.index + fullMatch.length;

      matches.push({
        matched: value,
        position: { start, end },
      });
    }

    // 6. redis-cli -a / mongo -p / cqlsh -p 등 (규칙 G)
    if (P_PASSWORD_COMMANDS.test(command)) {
      // redis-cli -a RedisAuthSecret 또는 --pass MyRedisPassword
      const redisAuthPattern = /\bredis-cli\b.*?(?:-a\s+|--pass\s+)([^\s]+)/g;
      while ((match = redisAuthPattern.exec(command)) !== null) {
        const value = match[1];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }

      // mongo -p MongoAdminPwd, cqlsh -p CassandraPwd
      const mongoCqlPattern = /\b(?:mongo|mongosh|cqlsh)\b.*?-p\s+([^\s]+)/g;
      while ((match = mongoCqlPattern.exec(command)) !== null) {
        const value = match[1];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 7. az login -p (규칙 G)
    if (AZ_LOGIN_PATTERN.test(command)) {
      const azPwPattern = /\baz\s+login\b.*?-p\s+([^\s]+)/g;
      while ((match = azPwPattern.exec(command)) !== null) {
        const value = match[1];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 8. docker/podman login -p (규칙 G)
    if (CONTAINER_LOGIN_COMMANDS.test(command)) {
      const containerPwPattern = /\b(?:docker|podman)\s+login\b.*?-p\s+([^\s]+)/g;
      while ((match = containerPwPattern.exec(command)) !== null) {
        const value = match[1];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 9. openssl -passin/-passout pass:value (규칙 B)
    const opensslPassPattern = /-pass(?:in|out)\s+pass:([^\s]+)/g;
    while ((match = opensslPassPattern.exec(command)) !== null) {
      const value = match[1];
      if (isVariableReference(value)) continue;
      const start = match.index + match[0].length - value.length;
      const end = match.index + match[0].length;
      matches.push({ matched: value, position: { start, end } });
    }

    // 10. openssl enc -pass pass:value (규칙 B)
    const opensslEncPassPattern = /-pass\s+pass:([^\s]+)/g;
    while ((match = opensslEncPassPattern.exec(command)) !== null) {
      const value = match[1];
      if (isVariableReference(value)) continue;
      const start = match.index + match[0].length - value.length;
      const end = match.index + match[0].length;
      matches.push({ matched: value, position: { start, end } });
    }

    // 11. gpg --passphrase value (규칙 B)
    const gpgPassPattern = /\bgpg\b.*?--passphrase\s+([^\s]+)/g;
    while ((match = gpgPassPattern.exec(command)) !== null) {
      const value = match[1];
      if (isVariableReference(value)) continue;
      const start = match.index + match[0].length - value.length;
      const end = match.index + match[0].length;
      matches.push({ matched: value, position: { start, end } });
    }

    // 12. htpasswd -b/-cb user password (규칙 C)
    // htpasswd [-cb] /path/file username password
    if (HTPASSWD_PATTERN.test(command)) {
      const htpasswdPattern = /\bhtpasswd\s+(?:-[a-zA-Z]*b[a-zA-Z]*\s+)?([^\s]+)\s+([^\s]+)\s+([^\s]+)/g;
      while ((match = htpasswdPattern.exec(command)) !== null) {
        // 마지막 인자가 비밀번호
        const password = match[3];
        if (isVariableReference(password)) continue;
        const start = match.index + match[0].length - password.length;
        const end = match.index + match[0].length;
        matches.push({ matched: password, position: { start, end } });
      }
    }

    // 13. keytool/jarsigner -storepass/-keypass value (규칙 D)
    if (JAVA_KEYSTORE_COMMANDS.test(command)) {
      const keystorePassPattern = /-(?:storepass|keypass|srcstorepass|deststorepass)\s+([^\s]+)/g;
      while ((match = keystorePassPattern.exec(command)) !== null) {
        const value = match[1];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 14. ssh-keygen -N/-P passphrase (규칙 J)
    // -N은 new passphrase, -P는 old passphrase
    if (SSH_KEYGEN_PATTERN.test(command)) {
      // 각각의 -N, -P 옵션을 개별적으로 찾음
      const sshKeygenPassPattern = /-([NP])\s+([^\s]+)/g;
      while ((match = sshKeygenPassPattern.exec(command)) !== null) {
        const value = match[2];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 15. http/https -a user:pass (HTTPie) (규칙 H)
    if (HTTPIE_PATTERN.test(command)) {
      const httpieAuthPattern = /\bhttps?\s+.*?-a\s+([^\s:]+):([^\s]+)/g;
      while ((match = httpieAuthPattern.exec(command)) !== null) {
        const pass = match[2];
        if (isVariableReference(pass)) continue;
        // user:pass에서 pass 부분만 가림
        const colonIdx = match[0].lastIndexOf(':');
        const start = match.index + colonIdx + 1;
        const end = match.index + match[0].length;
        matches.push({ matched: pass, position: { start, end } });
      }
    }

    // 16. sqlplus user/password@db (규칙 F - Oracle)
    if (SQLPLUS_PATTERN.test(command)) {
      // sqlplus scott/tiger@//host:port/db 또는 sqlplus user/pass@TNSNAME
      const sqlplusPattern = /\bsqlplus\s+([^\s\/]+)\/([^\s@]+)@/g;
      while ((match = sqlplusPattern.exec(command)) !== null) {
        const password = match[2];
        if (isVariableReference(password)) continue;
        // user/password에서 password 부분만 가림
        const slashIdx = match[0].lastIndexOf('/');
        const atIdx = match[0].lastIndexOf('@');
        const start = match.index + slashIdx + 1;
        const end = match.index + atIdx;
        matches.push({ matched: password, position: { start, end } });
      }
    }

    // 17. kubectl --from-literal=key=value (규칙 E)
    if (KUBECTL_PATTERN.test(command)) {
      const kubectlLiteralPattern = /--from-literal=([^=\s]+)=([^\s]+)/g;
      while ((match = kubectlLiteralPattern.exec(command)) !== null) {
        const key = match[1];
        const value = match[2];
        // 민감한 키 이름인 경우에만 가림
        if (!isSensitiveKeyName(key)) continue;
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 18. helm --set key=value (규칙 E)
    if (HELM_PATTERN.test(command)) {
      const helmSetPattern = /--set\s+([^=\s]+)=([^\s]+)/g;
      while ((match = helmSetPattern.exec(command)) !== null) {
        const key = match[1];
        const value = match[2];
        // 민감한 키 이름인 경우에만 가림
        if (!isSensitiveKeyName(key)) continue;
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 19. aws configure set aws_secret_access_key value (규칙 K)
    if (AWS_PATTERN.test(command)) {
      const awsConfigPattern = /\baws\s+configure\s+set\s+(aws_secret_access_key|aws_session_token)\s+([^\s]+)/g;
      while ((match = awsConfigPattern.exec(command)) !== null) {
        const value = match[2];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 20. mvn -Dkey=value (규칙 I)
    if (MVN_PATTERN.test(command)) {
      const mvnDPattern = /-D([^=\s]+)=([^\s]+)/g;
      while ((match = mvnDPattern.exec(command)) !== null) {
        const key = match[1];
        const value = match[2];
        // 민감한 키 이름인 경우에만 가림
        if (!isSensitiveKeyName(key)) continue;
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 21. gradle -Pkey=value (규칙 I)
    if (GRADLE_PATTERN.test(command)) {
      const gradlePPattern = /-P([^=\s]+)=([^\s]+)/g;
      while ((match = gradlePPattern.exec(command)) !== null) {
        const key = match[1];
        const value = match[2];
        // 민감한 키 이름인 경우에만 가림
        if (!isSensitiveKeyName(key)) continue;
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 22. poetry config http-basic.repo user password (규칙 I)
    if (POETRY_PATTERN.test(command)) {
      const poetryConfigPattern = /\bpoetry\s+config\s+http-basic\.[^\s]+\s+[^\s]+\s+([^\s]+)/g;
      while ((match = poetryConfigPattern.exec(command)) !== null) {
        const password = match[1];
        if (isVariableReference(password)) continue;
        const start = match.index + match[0].length - password.length;
        const end = match.index + match[0].length;
        matches.push({ matched: password, position: { start, end } });
      }
    }

    // 23. composer config http-basic.repo user password (규칙 I)
    if (COMPOSER_PATTERN.test(command)) {
      const composerConfigPattern = /\bcomposer\s+config\s+http-basic\.[^\s]+\s+[^\s]+\s+([^\s]+)/g;
      while ((match = composerConfigPattern.exec(command)) !== null) {
        const password = match[1];
        if (isVariableReference(password)) continue;
        const start = match.index + match[0].length - password.length;
        const end = match.index + match[0].length;
        matches.push({ matched: password, position: { start, end } });
      }
    }

    // 24. nuget setapikey value (규칙 I)
    if (NUGET_PATTERN.test(command)) {
      const nugetApiKeyPattern = /\bnuget\s+setapikey\s+([^\s]+)/g;
      while ((match = nugetApiKeyPattern.exec(command)) !== null) {
        const value = match[1];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 25. ansible --extra-vars "ansible_ssh_pass=xxx" (규칙 J)
    if (ANSIBLE_PATTERN.test(command)) {
      const ansiblePassPattern = /(?:ansible_ssh_pass|ansible_become_pass)=([^\s"']+)/g;
      while ((match = ansiblePassPattern.exec(command)) !== null) {
        const value = match[1];
        if (isVariableReference(value)) continue;
        const start = match.index + match[0].length - value.length;
        const end = match.index + match[0].length;
        matches.push({ matched: value, position: { start, end } });
      }
    }

    // 뒤에서부터 치환 (중복 제거 및 정렬)
    const uniqueMatches = deduplicateMatches(matches);
    const sortedMatches = uniqueMatches.sort((a, b) => b.position.start - a.position.start);

    for (const m of sortedMatches) {
      // 옵션 이름은 남기고 값만 가림
      const original = command.slice(m.position.start, m.position.end);

      // -pPassword -> -p[MASKED]
      if (original.startsWith('-p') && !original.startsWith('--')) {
        masked = masked.slice(0, m.position.start) + '-p' + MASKED + masked.slice(m.position.end);
      }
      // --password=value -> --password=[MASKED]
      else if (original.match(/^--\w+=/)) {
        const eqIdx = original.indexOf('=');
        masked =
          masked.slice(0, m.position.start) +
          original.slice(0, eqIdx + 1) +
          MASKED +
          masked.slice(m.position.end);
      }
      // --password value -> --password [MASKED]
      else if (original.match(/^--\w+\s/)) {
        const spaceIdx = original.search(/\s/);
        masked =
          masked.slice(0, m.position.start) +
          original.slice(0, spaceIdx + 1) +
          MASKED +
          masked.slice(m.position.end);
      }
      // 그 외 (Authorization 토큰, curl -u 비밀번호 등)
      else {
        masked = masked.slice(0, m.position.start) + MASKED + masked.slice(m.position.end);
      }
    }

    return { masked, matches: uniqueMatches };
  },
};

/** 중복 매칭 제거 (겹치는 범위) */
function deduplicateMatches(
  matches: MaskRuleResult['matches']
): MaskRuleResult['matches'] {
  if (matches.length === 0) return [];

  const sorted = [...matches].sort((a, b) => a.position.start - b.position.start);
  const result: MaskRuleResult['matches'] = [sorted[0]];

  for (let i = 1; i < sorted.length; i++) {
    const last = result[result.length - 1];
    const curr = sorted[i];

    // 겹치지 않으면 추가
    if (curr.position.start >= last.position.end) {
      result.push(curr);
    }
    // 겹치면 더 긴 것 선택
    else if (curr.position.end > last.position.end) {
      result[result.length - 1] = curr;
    }
  }

  return result;
}
