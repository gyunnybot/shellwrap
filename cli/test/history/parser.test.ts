import { describe, it, expect } from 'vitest';
import * as fs from 'node:fs';
import * as path from 'node:path';
import { parseBashHistory } from '../../src/history/parser/bash.js';
import { parseZshHistory } from '../../src/history/parser/zsh.js';
import { unmetafy } from '../../src/history/unmetafy.js';

const fixturesDir = path.join(__dirname, '..', 'fixtures');

describe('Bash Parser', () => {
  describe('basic format', () => {
    it('should parse basic bash history', () => {
      const content = fs.readFileSync(path.join(fixturesDir, 'bash-basic.txt'), 'utf-8');
      const result = parseBashHistory(content);

      expect(result.entries.length).toBe(10);
      expect(result.entries[0].command).toBe('ls -la');
      expect(result.entries[0].timestamp).toBeNull();
      expect(result.entries[0].lineNumber).toBe(1);
      expect(result.skippedLines).toBe(0);
    });

    it('should handle multiline commands with backslash', () => {
      const content = fs.readFileSync(path.join(fixturesDir, 'bash-multiline.txt'), 'utf-8');
      const result = parseBashHistory(content);

      expect(result.entries.length).toBe(5);
      expect(result.entries[1].command).toBe('echo "hello" && \n  echo "world"');
      expect(result.entries[3].command).toContain('docker run');
      expect(result.entries[3].command).toContain('nginx');
    });
  });

  describe('timed format (HISTTIMEFORMAT)', () => {
    it('should parse bash history with timestamps', () => {
      const content = fs.readFileSync(path.join(fixturesDir, 'bash-timed.txt'), 'utf-8');
      const result = parseBashHistory(content);

      expect(result.entries.length).toBe(5);
      expect(result.entries[0].command).toBe('git status');
      expect(result.entries[0].timestamp).toBe(1700000000);
      expect(result.entries[1].timestamp).toBe(1700000100);
    });

    it('should handle multiline commands between timestamps', () => {
      const content = fs.readFileSync(path.join(fixturesDir, 'bash-timed.txt'), 'utf-8');
      const result = parseBashHistory(content);

      // echo "multi\nline\ncommand" 명령어
      const multilineEntry = result.entries.find((e) => e.command.includes('multi'));
      expect(multilineEntry).toBeDefined();
      expect(multilineEntry?.command).toContain('line');
      expect(multilineEntry?.command).toContain('command');
    });
  });

  describe('short hash comments', () => {
    it('should treat short # numbers as commands, not timestamps', () => {
      const content = fs.readFileSync(path.join(fixturesDir, 'bash-short-hash.txt'), 'utf-8');
      const result = parseBashHistory(content);

      // #123, #99는 명령어로 처리되어야 함
      expect(result.entries.length).toBe(6);
      expect(result.entries.some((e) => e.command === '#123')).toBe(true);
      expect(result.entries.some((e) => e.command === '#99')).toBe(true);
      expect(result.entries.every((e) => e.timestamp === null)).toBe(true);
    });
  });
});

describe('Zsh Parser', () => {
  describe('basic format', () => {
    it('should parse basic zsh history', () => {
      const content = fs.readFileSync(path.join(fixturesDir, 'zsh-basic.txt'), 'utf-8');
      const result = parseZshHistory(content);

      expect(result.entries.length).toBe(10);
      expect(result.entries[0].command).toBe('ls -la');
      expect(result.entries[0].timestamp).toBeNull();
      expect(result.skippedLines).toBe(0);
    });
  });

  describe('extended format', () => {
    it('should parse extended zsh history with timestamps', () => {
      const content = fs.readFileSync(path.join(fixturesDir, 'zsh-extended.txt'), 'utf-8');
      const result = parseZshHistory(content);

      expect(result.entries.length).toBe(10);
      expect(result.entries[0].command).toBe('git status');
      expect(result.entries[0].timestamp).toBe(1700000000);
      expect(result.entries[1].timestamp).toBe(1700000100);
    });

    it('should handle multiline commands in extended format', () => {
      const content = fs.readFileSync(path.join(fixturesDir, 'zsh-multiline.txt'), 'utf-8');
      const result = parseZshHistory(content);

      expect(result.entries.length).toBe(5);

      // docker 명령어는 여러 줄
      const dockerEntry = result.entries.find((e) => e.command.includes('docker run'));
      expect(dockerEntry).toBeDefined();
      expect(dockerEntry?.command).toContain('--name mycontainer');
      expect(dockerEntry?.command).toContain('nginx:latest');

      // heredoc 명령어
      const heredocEntry = result.entries.find((e) => e.command.includes('heredoc'));
      expect(heredocEntry).toBeDefined();
      expect(heredocEntry?.command).toContain('multiple lines');
    });
  });
});

describe('Unmetafy', () => {
  it('should decode metafied bytes', () => {
    // 0x83 0xA3 -> 0x83 (0xA3 XOR 0x20 = 0x83)
    const input = Buffer.from([0x83, 0xA3]);
    const result = unmetafy(input);

    expect(result.buffer).toEqual(Buffer.from([0x83]));
    expect(result.truncatedMetaCount).toBe(0);
  });

  it('should handle truncated meta at end of file', () => {
    const input = Buffer.from([0x41, 0x42, 0x83]); // AB + 홀로 있는 0x83
    const result = unmetafy(input);

    expect(result.buffer).toEqual(Buffer.from([0x41, 0x42]));
    expect(result.truncatedMetaCount).toBe(1);
  });

  it('should decode metafied Korean character', () => {
    // 갃 (U+AC03) = UTF-8: 0xEA 0xB0 0x83
    // metafy 후: 0xEA 0xB0 0x83 0xA3
    const metafied = Buffer.from([0xEA, 0xB0, 0x83, 0xA3]);
    const result = unmetafy(metafied);

    expect(result.buffer.toString('utf-8')).toBe('갃');
    expect(result.truncatedMetaCount).toBe(0);
  });
});

describe('Zsh Metafy Integration', () => {
  it('should correctly parse zsh file with metafied Korean', () => {
    const rawBuffer = fs.readFileSync(path.join(fixturesDir, 'zsh-metafy.bin'));
    const { buffer } = unmetafy(rawBuffer);
    const content = buffer.toString('utf-8');
    const result = parseZshHistory(content);

    expect(result.entries.length).toBe(3);
    expect(result.entries[0].command).toBe('echo hello');
    expect(result.entries[1].command).toBe('echo 갃'); // 복원된 한글
    expect(result.entries[2].command).toBe('ls -la');
  });
});
