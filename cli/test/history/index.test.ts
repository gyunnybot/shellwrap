import { describe, it, expect } from 'vitest';
import * as path from 'node:path';
import { readHistory } from '../../src/history/index.js';

const fixturesDir = path.join(__dirname, '..', 'fixtures');

describe('readHistory', () => {
  describe('bash', () => {
    it('should read basic bash history', () => {
      const result = readHistory({
        file: path.join(fixturesDir, 'bash-basic.txt'),
        shell: 'bash',
      });

      expect(result.shell).toBe('bash');
      expect(result.summary.totalLines).toBe(10);
      expect(result.summary.skippedLines).toBe(0);
      expect(result.summary.timedLines).toBe(0);
    });

    it('should read timed bash history', () => {
      const result = readHistory({
        file: path.join(fixturesDir, 'bash-timed.txt'),
        shell: 'bash',
      });

      expect(result.shell).toBe('bash');
      expect(result.summary.totalLines).toBe(5);
      expect(result.summary.timedLines).toBe(5);
    });
  });

  describe('zsh', () => {
    it('should read basic zsh history', () => {
      const result = readHistory({
        file: path.join(fixturesDir, 'zsh-basic.txt'),
        shell: 'zsh',
      });

      expect(result.shell).toBe('zsh');
      expect(result.summary.totalLines).toBe(10);
      expect(result.summary.skippedLines).toBe(0);
      expect(result.summary.timedLines).toBe(0);
    });

    it('should read extended zsh history', () => {
      const result = readHistory({
        file: path.join(fixturesDir, 'zsh-extended.txt'),
        shell: 'zsh',
      });

      expect(result.shell).toBe('zsh');
      expect(result.summary.totalLines).toBe(10);
      expect(result.summary.timedLines).toBe(10);
    });

    it('should handle metafied Korean characters', () => {
      const result = readHistory({
        file: path.join(fixturesDir, 'zsh-metafy.bin'),
        shell: 'zsh',
      });

      expect(result.shell).toBe('zsh');
      expect(result.summary.totalLines).toBe(3);
      expect(result.entries[1].command).toBe('echo 갃');
    });

    it('should read multiline zsh commands', () => {
      const result = readHistory({
        file: path.join(fixturesDir, 'zsh-multiline.txt'),
        shell: 'zsh',
      });

      expect(result.summary.totalLines).toBe(5);

      const dockerCmd = result.entries.find((e) => e.command.includes('docker'));
      expect(dockerCmd?.command).toContain('nginx:latest');
    });
  });
});
