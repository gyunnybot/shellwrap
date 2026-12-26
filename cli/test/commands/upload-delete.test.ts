/**
 * upload와 delete 명령 테스트
 *
 * 통합 테스트(가짜 서버)는 수동으로 실행:
 * 1. npm run mock-server (별도 터미널)
 * 2. SHELLWRAP_API_URL=http://localhost:3456 node dist/cli.js upload --file test/fixtures/fake-history-upload.txt --shell zsh
 */

import { describe, it, expect, beforeEach, afterEach } from 'vitest';
import * as fs from 'node:fs';
import * as path from 'node:path';
import * as os from 'node:os';
import { execSync } from 'node:child_process';
import { setStoragePath, loadUploads, addUpload, removeUpload, findUpload } from '../../src/storage/uploads.js';

describe('uploads.json 저장소', () => {
  let tempDir: string;
  let uploadsPath: string;

  beforeEach(() => {
    tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'shellwrap-storage-'));
    uploadsPath = path.join(tempDir, 'uploads.json');
    setStoragePath(uploadsPath);
  });

  afterEach(() => {
    fs.rmSync(tempDir, { recursive: true, force: true });
    setStoragePath(null);
  });

  it('업로드 추가', () => {
    addUpload({
      id: 'test123',
      deleteToken: 'dt_test',
      url: 'http://example.com/r/test123',
      createdAt: new Date().toISOString(),
    });

    const uploads = loadUploads();
    expect(uploads.length).toBe(1);
    expect(uploads[0].id).toBe('test123');
  });

  it('업로드 제거', () => {
    addUpload({
      id: 'test123',
      deleteToken: 'dt_test',
      url: 'http://example.com/r/test123',
      createdAt: new Date().toISOString(),
    });

    const removed = removeUpload('test123');
    expect(removed).toBe(true);

    const uploads = loadUploads();
    expect(uploads.length).toBe(0);
  });

  it('존재하지 않는 ID 제거 시 false', () => {
    const removed = removeUpload('nonexistent');
    expect(removed).toBe(false);
  });

  it('ID로 업로드 찾기', () => {
    addUpload({
      id: 'test123',
      deleteToken: 'dt_test',
      url: 'http://example.com/r/test123',
      createdAt: new Date().toISOString(),
    });

    const found = findUpload('test123');
    expect(found).not.toBeUndefined();
    expect(found?.deleteToken).toBe('dt_test');

    const notFound = findUpload('nonexistent');
    expect(notFound).toBeUndefined();
  });

  it('7일 지난 항목 자동 정리', () => {
    const eightDaysAgo = new Date(Date.now() - 8 * 24 * 60 * 60 * 1000).toISOString();
    const now = new Date().toISOString();

    // 직접 파일에 쓰기 (7일 지난 항목 포함)
    const data = {
      uploads: [
        { id: 'old', deleteToken: 'dt_old', url: 'http://old', createdAt: eightDaysAgo },
        { id: 'new', deleteToken: 'dt_new', url: 'http://new', createdAt: now },
      ],
    };
    fs.mkdirSync(path.dirname(uploadsPath), { recursive: true });
    fs.writeFileSync(uploadsPath, JSON.stringify(data));

    // 로드하면 오래된 항목 제거됨
    const uploads = loadUploads();
    expect(uploads.length).toBe(1);
    expect(uploads[0].id).toBe('new');
  });

  it('파일 권한 600', () => {
    addUpload({
      id: 'test123',
      deleteToken: 'dt_test',
      url: 'http://example.com/r/test123',
      createdAt: new Date().toISOString(),
    });

    const stats = fs.statSync(uploadsPath);
    const mode = stats.mode & 0o777;
    expect(mode).toBe(0o600);
  });
});

describe('delete 명령 (로컬 테스트)', () => {
  let tempDir: string;
  let uploadsPath: string;

  beforeEach(() => {
    tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'shellwrap-delete-'));
    uploadsPath = path.join(tempDir, 'uploads.json');
  });

  afterEach(() => {
    fs.rmSync(tempDir, { recursive: true, force: true });
  });

  it('ID 없이 실행하면 목록 출력 (빈 목록)', () => {
    const result = execSync('node dist/cli.js delete', {
      env: {
        ...process.env,
        SHELLWRAP_UPLOADS_PATH: uploadsPath,
      },
      encoding: 'utf-8',
    });

    expect(result).toContain('저장된 업로드가 없어요');
  });

  it('ID 없이 실행하면 목록 출력 (항목 있음)', () => {
    // 직접 파일에 쓰기
    const data = {
      uploads: [{
        id: 'test123',
        deleteToken: 'dt_test',
        url: 'http://example.com/r/test123',
        createdAt: new Date().toISOString(),
      }],
    };
    fs.mkdirSync(path.dirname(uploadsPath), { recursive: true });
    fs.writeFileSync(uploadsPath, JSON.stringify(data), { mode: 0o600 });

    const result = execSync('node dist/cli.js delete', {
      env: {
        ...process.env,
        SHELLWRAP_UPLOADS_PATH: uploadsPath,
      },
      encoding: 'utf-8',
    });

    expect(result).toContain('저장된 업로드 목록');
    expect(result).toContain('test123');
  });

  it('존재하지 않는 ID', () => {
    try {
      execSync('node dist/cli.js delete nonexistent', {
        env: {
          ...process.env,
          SHELLWRAP_UPLOADS_PATH: uploadsPath,
        },
        encoding: 'utf-8',
        stdio: 'pipe',
      });
      expect.fail('should throw');
    } catch (error: any) {
      expect(error.stderr || error.stdout).toContain('찾을 수 없어요');
    }
  });
});
