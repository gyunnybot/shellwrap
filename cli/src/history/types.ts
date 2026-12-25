/**
 * 셸 히스토리 관련 타입 정의
 */

/** 한 줄의 명령어 */
export interface HistoryEntry {
  /** 원래 명령어 (민감 정보 가리기 전) */
  command: string;
  /** Unix timestamp (없으면 null) */
  timestamp: number | null;
  /**
   * 원본 파일에서의 줄 번호
   * @internal 내부 디버깅용. 서버로 보내지 않음.
   */
  lineNumber: number;
}

/** 히스토리 읽기 결과 */
export interface HistoryResult {
  entries: HistoryEntry[];
  shell: ShellType;
  summary: HistorySummary;
}

/** 히스토리 요약 */
export interface HistorySummary {
  /** 읽은 명령어 수 (entries.length). docs/card.md의 totalLines와 동일 */
  totalLines: number;
  /** 건너뛴 줄 수 (파싱 실패, 깨진 줄 등) */
  skippedLines: number;
  /** 시각이 있는 명령어 수 */
  timedLines: number;
}

/** 지원하는 셸 종류 */
export type ShellType = 'bash' | 'zsh';

/** 히스토리 읽기 옵션 */
export interface ReadHistoryOptions {
  /** --file 옵션으로 지정한 파일 경로 */
  file?: string;
  /** --shell 옵션으로 지정한 셸 종류 */
  shell?: ShellType;
}
