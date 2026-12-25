/**
 * 명령어 정규화 관련 타입 정의
 */

/** 정규화 규칙 버전 */
export const NORMALIZER_VERSION = 1;

/** 정규화된 명령어 한 개 */
export interface NormalizedCommand {
  /** 명령어 이름 (예: "git") */
  name: string;
  /** 서브커맨드 (예: ["stash", "pop"], 없으면 빈 배열) */
  subcommands: string[];
  /** 옵션들 (예: ["-m", "--force"]) */
  options: string[];
  /** 정규화된 전체 문자열 (예: "git commit -m <ARG>") */
  normalized: string;
}

/** 한 줄 정규화 결과 */
export interface NormalizeResult {
  /**
   * 원래 명령어 (가려진 상태)
   * @internal CLI 내부에서 단축키 카드 계산에만 사용. 결과 파일에 포함하지 않음.
   */
  original: string;
  /** 분리된 명령어들 */
  commands: NormalizedCommand[];
  /** 정규화된 전체 줄 (파이프 등 연결 유지) */
  normalized: string;
}

/** 토큰 타입 */
export type Token =
  | string
  | { op: string }  // 연산자: |, &&, ||, ;, >, >>, <, etc.
  | { comment: string }  // 주석
  | { pattern: string; op: 'glob' }  // glob 패턴
  ;
