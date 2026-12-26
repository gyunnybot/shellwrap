/**
 * upload와 delete 명령 테스트
 *
 * 가짜 서버를 사용하는 통합 테스트는 타이밍 문제로 CI에서 불안정할 수 있음.
 * 수동 통합 테스트:
 *   1. npm run mock-server (별도 터미널)
 *   2. SHELLWRAP_API_URL=http://localhost:3456 node dist/cli.js upload --file test/fixtures/fake-history-upload.txt --shell zsh
 */

import { describe, it, expect, beforeEach, afterEach, beforeAll } from 'vitest';
import * as fs from 'node:fs';
import * as path from 'node:path';
import * as os from 'node:os';
import { execSync, spawn } from 'node:child_process';
import { setStoragePath, loadUploads, addUpload, removeUpload, findUpload } from '../../src/storage/uploads.js';
import { startMockServer, type MockServer } from '../mock-server.js';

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

    const data = {
      uploads: [
        { id: 'old', deleteToken: 'dt_old', url: 'http://old', createdAt: eightDaysAgo },
        { id: 'new', deleteToken: 'dt_new', url: 'http://new', createdAt: now },
      ],
    };
    fs.mkdirSync(path.dirname(uploadsPath), { recursive: true });
    fs.writeFileSync(uploadsPath, JSON.stringify(data));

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

describe('네트워크 에러 메시지', () => {
  let tempDir: string;
  let uploadsPath: string;
  let historyFile: string;

  beforeEach(() => {
    tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'shellwrap-network-'));
    uploadsPath = path.join(tempDir, 'uploads.json');
    historyFile = path.join(tempDir, 'history.txt');

    // 100줄의 간단한 히스토리 파일 생성
    const historyContent = Array.from({ length: 100 }, (_, i) =>
      `: ${1700000000 + i}:0;git status`
    ).join('\n');
    fs.writeFileSync(historyFile, historyContent);
  });

  afterEach(() => {
    fs.rmSync(tempDir, { recursive: true, force: true });
  });

  it('연결 불가 시 에러 메시지', () => {
    // 존재하지 않는 주소로 요청하면 즉시 실패
    try {
      execSync(`node dist/cli.js upload --file "${historyFile}" --shell zsh --yes`, {
        env: {
          ...process.env,
          SHELLWRAP_API_URL: 'http://127.0.0.1:1', // 연결 불가
          SHELLWRAP_UPLOADS_PATH: uploadsPath,
        },
        encoding: 'utf-8',
        stdio: 'pipe',
        timeout: 30000,
      });
      expect.fail('should throw');
    } catch (error: any) {
      const output = (error.stdout || '') + (error.stderr || '');
      expect(output).toContain('서버에 연결할 수 없어요');
    }
  });
});

describe('SIGINT 처리', () => {
  let server: MockServer;
  let tempDir: string;
  let uploadsPath: string;
  let historyFile: string;

  beforeEach(async () => {
    tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'shellwrap-sigint-'));
    uploadsPath = path.join(tempDir, 'uploads.json');
    historyFile = path.join(tempDir, 'history.txt');

    const historyContent = Array.from({ length: 100 }, (_, i) =>
      `: ${1700000000 + i}:0;git status`
    ).join('\n');
    fs.writeFileSync(historyFile, historyContent);
  });

  afterEach(async () => {
    if (server) await server.close();
    fs.rmSync(tempDir, { recursive: true, force: true });
  });

  it('폴링 중 SIGINT로 종료', async () => {
    server = await startMockServer({ mode: 'slow' });
    await new Promise((r) => setTimeout(r, 100));

    const child = spawn('node', [
      'dist/cli.js', 'upload',
      '--file', historyFile,
      '--shell', 'zsh',
      '--yes',
    ], {
      env: {
        ...process.env,
        SHELLWRAP_API_URL: server.url,
        SHELLWRAP_UPLOADS_PATH: uploadsPath,
        SHELLWRAP_POLL_INTERVAL: '100',
        SHELLWRAP_POLL_MAX_DURATION: '60000',
      },
    });

    let output = '';
    child.stdout?.on('data', (data) => { output += data.toString(); });
    child.stderr?.on('data', (data) => { output += data.toString(); });

    // 폴링이 시작될 때까지 대기
    await new Promise((resolve) => setTimeout(resolve, 1500));

    // SIGINT 전송
    child.kill('SIGINT');

    // 종료 대기
    const exitCode = await new Promise<number | null>((resolve) => {
      child.on('close', resolve);
    });

    expect(output).toContain('중단');
    expect([0, 130, null]).toContain(exitCode);
  });
});

describe('업로드 본문 검증', () => {
  let server: MockServer;
  let tempDir: string;
  let uploadsPath: string;
  let historyFile: string;

  beforeEach(async () => {
    tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'shellwrap-body-'));
    uploadsPath = path.join(tempDir, 'uploads.json');
    historyFile = path.join(tempDir, 'history.txt');
  });

  afterEach(async () => {
    if (server) await server.close();
    fs.rmSync(tempDir, { recursive: true, force: true });
  });

  it('민감 정보가 본문에 포함되지 않음', async () => {
    server = await startMockServer({ mode: 'normal' });
    await new Promise((r) => setTimeout(r, 100));

    // 민감 정보가 포함된 히스토리
    const sensitiveHistory = [
      ': 1700000001:0;mysql -u root -pSecretPass123',
      ': 1700000002:0;export API_KEY=sk-secret-key-12345',
      ...Array.from({ length: 100 }, (_, i) =>
        `: ${1700000100 + i}:0;ls`
      ),
    ].join('\n');
    fs.writeFileSync(historyFile, sensitiveHistory);

    // spawn을 사용해서 비동기로 실행
    const child = spawn('node', [
      'dist/cli.js', 'upload',
      '--file', historyFile,
      '--shell', 'zsh',
      '--yes',
    ], {
      env: {
        ...process.env,
        SHELLWRAP_API_URL: server.url,
        SHELLWRAP_UPLOADS_PATH: uploadsPath,
        SHELLWRAP_POLL_INTERVAL: '100',
        SHELLWRAP_POLL_MAX_DURATION: '5000',
      },
    });

    // 완료까지 대기
    await new Promise<void>((resolve) => {
      child.on('close', () => resolve());
    });

    const body = server.getLastRequestBody();
    // 민감 정보 원본이 없어야 함
    expect(body).not.toContain('SecretPass123');
    expect(body).not.toContain('sk-secret-key-12345');
    // 마스킹된 항목 수가 기록됨
    expect(body).toContain('"maskedItems":2');
    // 정규화된 명령어에 원본 값이 없음
    expect(body).toContain('-p<ARG>');  // 비밀번호가 <ARG>로 대체됨
  });
});
