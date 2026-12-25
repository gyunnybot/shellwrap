import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import * as path from 'node:path';
import { detectHistoryFile, HistoryFileNotFoundError } from '../../src/history/detect.js';

const fixturesDir = path.join(__dirname, '..', 'fixtures');

describe('detectHistoryFile', () => {
  const originalEnv = { ...process.env };

  beforeEach(() => {
    // 환경 변수 초기화
    delete process.env.HISTFILE;
  });

  afterEach(() => {
    process.env = { ...originalEnv };
  });

  it('should use --file option when provided', () => {
    const filePath = path.join(fixturesDir, 'zsh-basic.txt');
    const result = detectHistoryFile({ file: filePath });

    expect(result.filePath).toBe(filePath);
    expect(result.shell).toBe('zsh'); // 파일 이름에서 추론
  });

  it('should use --shell option to override detection', () => {
    const filePath = path.join(fixturesDir, 'bash-basic.txt');
    const result = detectHistoryFile({ file: filePath, shell: 'zsh' });

    expect(result.filePath).toBe(filePath);
    expect(result.shell).toBe('zsh'); // 옵션으로 지정
  });

  it('should throw HistoryFileNotFoundError for non-existent file', () => {
    expect(() => {
      detectHistoryFile({ file: '/nonexistent/path/history' });
    }).toThrow(HistoryFileNotFoundError);
  });

  it('should include searched paths in error message', () => {
    try {
      detectHistoryFile({ file: '/nonexistent/path/history' });
    } catch (error) {
      expect(error).toBeInstanceOf(HistoryFileNotFoundError);
      expect((error as HistoryFileNotFoundError).searchedPaths).toContain('/nonexistent/path/history');
    }
  });
});
