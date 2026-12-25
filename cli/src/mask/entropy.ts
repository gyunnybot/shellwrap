/**
 * 엔트로피 계산
 *
 * Shannon entropy를 사용하여 문자열의 무작위성을 측정한다.
 * 완전히 무작위인 문자열은 높은 엔트로피를, 반복되는 패턴은 낮은 엔트로피를 가진다.
 *
 * 참고: 16자 문자열에서 모든 문자가 다르면 엔트로피는 log2(16) = 4.0 bits/char가 최대값이다.
 * 기준값 3.5는 약간의 반복을 허용하면서도 무작위 토큰을 잡기 위한 값이다.
 */

/**
 * 문자열의 Shannon 엔트로피 계산 (bits per character)
 */
export function calculateEntropy(s: string): number {
  if (s.length === 0) return 0;

  const freq: Record<string, number> = {};
  for (const c of s) {
    freq[c] = (freq[c] || 0) + 1;
  }

  let entropy = 0;
  for (const count of Object.values(freq)) {
    const p = count / s.length;
    entropy -= p * Math.log2(p);
  }

  return entropy;
}

/**
 * 문자열이 고엔트로피 무작위 문자열인지 판단
 *
 * 조건:
 * 1. 길이 16자 이상
 * 2. 영문자와 숫자가 둘 다 포함됨
 * 3. `-`나 `_`로 영단어를 이은 형태가 아님 (예: platform-browser-dynamic)
 * 4. `/`나 `.`이 들어 있지 않음 (경로, 도메인, 파일 이름 제외)
 * 5. 안전 패턴에 해당하지 않음
 * 6. 엔트로피 3.5 bits/char 이상
 */
export function isHighEntropyString(s: string): boolean {
  // 1. 길이 16자 이상
  if (s.length < 16) return false;

  // 2. 영문자와 숫자가 둘 다 포함됨
  const hasLetter = /[A-Za-z]/.test(s);
  const hasDigit = /\d/.test(s);
  if (!hasLetter || !hasDigit) return false;

  // 3. 영단어를 이은 형태 제외 (소문자-소문자 또는 대문자-대문자 패턴)
  // 예: platform-browser-dynamic, MY_CONSTANT_NAME
  if (isWordJoined(s)) return false;

  // 4. `/`나 `.`이 들어 있지 않음
  if (s.includes('/') || s.includes('.')) return false;

  // 5. 안전 패턴 체크
  if (isSafePattern(s)) return false;

  // 6. 엔트로피 3.5 이상
  return calculateEntropy(s) >= 3.5;
}

/**
 * `-`나 `_`로 영단어를 이은 형태인지 판단
 */
function isWordJoined(s: string): boolean {
  // 소문자로 이루어진 단어들이 -나 _로 연결된 경우
  // 예: platform-browser-dynamic, my_variable_name
  const lowerJoined = /^[a-z]+([_-][a-z]+)+$/i.test(s);
  if (lowerJoined) {
    // 각 부분이 최소 2글자 이상의 단어인지 확인
    const parts = s.split(/[_-]/);
    if (parts.every((p) => p.length >= 2 && /^[a-z]+$/i.test(p))) {
      return true;
    }
  }
  return false;
}

/**
 * 안전 패턴인지 확인 (가리지 않아도 되는 패턴)
 */
function isSafePattern(s: string): boolean {
  const safePatterns = [
    /^[a-f0-9]{40}$/i, // git commit hash (40자 hex)
    /^[a-f0-9]{64}$/i, // 64자 hex (sha256)
    /^[a-f0-9]{7,8}$/i, // git short hash
    /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i, // UUID
    /^v?\d+\.\d+\.\d+/, // semver
    /^sha256:[a-f0-9]{64}$/i, // sha256: 다이제스트
  ];

  return safePatterns.some((pattern) => pattern.test(s));
}
