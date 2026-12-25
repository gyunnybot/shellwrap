/**
 * 민감 정보 가리기 관련 타입 정의
 */

/** 가리기 결과 */
export interface MaskResult {
  /**
   * 원래 명령어
   * @security 비밀 값 포함. 로그, 파일, 터미널 출력에 절대 포함하지 않음.
   */
  original: string;
  /** 가려진 명령어 */
  masked: string;
  /** 걸린 규칙 목록 */
  matches: MaskMatch[];
}

/** 개별 매칭 정보 */
export interface MaskMatch {
  /** 규칙 이름 */
  rule: string;
  /**
   * 매칭된 원본 문자열
   * @security 비밀 값 포함. 로그, 파일, 터미널 출력에 절대 포함하지 않음.
   */
  matched: string;
  /** 위치 */
  position: { start: number; end: number };
}

/** 가리기 요약 */
export interface MaskSummary {
  /** 처리한 명령어 수 */
  totalCommands: number;
  /** 가린 명령어 수 */
  maskedCommands: number;
  /** 가린 항목 수 (한 줄에 여러 개 가능) */
  totalMatches: number;
  /** 규칙별 매칭 수 */
  byRule: Record<string, number>;
}

/** 마스킹 규칙 인터페이스 */
export interface MaskRule {
  /** 규칙 이름 */
  name: string;
  /** 규칙 설명 */
  description: string;
  /** 명령어에서 민감 정보를 찾아 가림 */
  apply(command: string): MaskRuleResult;
}

/** 규칙 적용 결과 */
export interface MaskRuleResult {
  /** 가려진 명령어 */
  masked: string;
  /** 매칭된 항목들 */
  matches: Omit<MaskMatch, 'rule'>[];
}

/** 마스킹 상수 */
export const MASKED = '[MASKED]';
