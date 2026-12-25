/**
 * 마스킹 규칙 목록
 *
 * 처리 순서:
 * 1. 토큰 접두사 (가장 확실한 패턴)
 * 2. URL 계정 정보 (구조가 명확)
 * 3. 환경 변수 대입 (변수 이름으로 판단)
 * 4. 비밀번호 옵션 (컨텍스트 필요)
 * 5. 고엔트로피 문자열 (마지막, 오탐 가능성 있음)
 */

import type { MaskRule } from '../types.js';
import { tokenPrefixRule } from './token-prefix.js';
import { urlCredentialRule } from './url-credential.js';
import { envAssignmentRule } from './env-assignment.js';
import { passwordOptionRule } from './password-option.js';
import { highEntropyRule } from './high-entropy.js';

/** 규칙 목록 (처리 순서대로) */
export const rules: MaskRule[] = [
  tokenPrefixRule,
  urlCredentialRule,
  envAssignmentRule,
  passwordOptionRule,
  highEntropyRule,
];

export { tokenPrefixRule } from './token-prefix.js';
export { urlCredentialRule } from './url-credential.js';
export { envAssignmentRule } from './env-assignment.js';
export { passwordOptionRule } from './password-option.js';
export { highEntropyRule } from './high-entropy.js';
