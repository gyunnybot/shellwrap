/**
 * 민감한 키 이름 판단 유틸리티
 *
 * 환경 변수명, 옵션 키, 폼 필드 등의 이름이 비밀 값을 가리키는지 판단한다.
 * 여러 규칙에서 공통으로 사용한다.
 */

/**
 * 민감 키워드 목록 (소문자)
 * - pass: 정확히 단어일 때만 (bypass 제외)
 * - api + key: 연속해서 나오면 민감
 */
const SENSITIVE_KEYWORDS = [
  'password',
  'passwd',
  'pass',
  'secret',
  'token',
  'apikey',
  'credential',
  'credentials',
  'auth',
];

/**
 * 키 이름을 단어 경계로 분리
 *
 * 분리 기준:
 * - `.` (점)
 * - `_` (언더스코어)
 * - `-` (하이픈)
 * - camelCase 경계 (소문자→대문자, 대문자→소문자)
 *
 * 예시:
 * - "API_KEY" → ["api", "key"]
 * - "dbPassword" → ["db", "password"]
 * - "client.secret" → ["client", "secret"]
 * - "api-key" → ["api", "key"]
 * - "HTTPClient" → ["http", "client"]
 */
function splitKeyName(keyName: string): string[] {
  // 1. 점, 언더스코어, 하이픈으로 먼저 분리
  const parts = keyName.split(/[._-]/);

  // 2. 각 부분에서 camelCase 분리
  const result: string[] = [];
  for (const part of parts) {
    if (!part) continue;

    // camelCase 분리:
    // - 소문자 뒤 대문자 앞에서 자름: "dbPassword" → ["db", "Password"]
    // - 대문자 연속 뒤 소문자 앞에서 자름: "HTTPClient" → ["HTTP", "Client"]
    // 대문자만으로 된 단어는 그대로 유지: "API" → ["API"]
    const camelParts = part.split(/(?<=[a-z])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])/);
    for (const cp of camelParts) {
      if (cp) {
        result.push(cp.toLowerCase());
      }
    }
  }

  return result;
}

/**
 * 키 이름이 민감한 값을 가리키는지 판단
 *
 * @param keyName - 환경 변수명, 옵션 키, 폼 필드명 등
 * @returns 민감 키워드를 포함하면 true
 *
 * 판단 기준:
 * 1. 단어 경계로 분리 후 민감 키워드와 일치하는 단어 찾기
 * 2. "api" + "key"가 연속하면 민감
 * 3. "pass"는 정확히 단어일 때만 (bypass 제외)
 *
 * 예시:
 * - "API_KEY" → true (KEY 포함)
 * - "DB_PASSWORD" → true (PASSWORD 포함)
 * - "KEYBOARD" → false (KEY가 단어의 일부)
 * - "bypass_flag" → false (pass가 단어의 일부)
 * - "client_secret" → true (SECRET 포함)
 * - "dbPassword" → true (password 포함)
 */
export function isSensitiveKeyName(keyName: string): boolean {
  const parts = splitKeyName(keyName);

  // 단일 키워드 매칭
  for (const part of parts) {
    if (SENSITIVE_KEYWORDS.includes(part)) {
      return true;
    }
  }

  // "api" + "key" 연속 체크
  for (let i = 0; i < parts.length - 1; i++) {
    if (parts[i] === 'api' && parts[i + 1] === 'key') {
      return true;
    }
  }

  return false;
}

/**
 * 테스트용 export
 */
export { splitKeyName as _splitKeyName };
