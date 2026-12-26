/**
 * 업로드 토큰 저장소
 *
 * ~/.config/shellwrap/uploads.json에 삭제 토큰을 저장한다.
 * 파일 권한 600 (본인만 읽기·쓰기)
 */

import * as fs from 'node:fs';
import * as path from 'node:path';
import * as os from 'node:os';

/** 저장되는 업로드 정보 */
export interface UploadEntry {
  id: string;
  deleteToken: string;
  url: string;
  createdAt: string; // ISO 8601
}

/** uploads.json 파일 형식 */
interface UploadsFile {
  uploads: UploadEntry[];
}

/** 7일을 밀리초로 */
const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;

/** 기본 저장 경로 */
function getDefaultStoragePath(): string {
  return path.join(os.homedir(), '.config', 'shellwrap', 'uploads.json');
}

/** 저장 경로 (테스트용으로 덮어쓰기 가능) */
let storagePath: string | null = null;

/** 저장 경로 설정 (테스트용) */
export function setStoragePath(newPath: string | null): void {
  storagePath = newPath;
}

/** 저장 경로 가져오기 */
export function getStoragePath(): string {
  // 환경 변수 우선 (CLI 프로세스에 전달 가능)
  if (process.env.SHELLWRAP_UPLOADS_PATH) {
    return process.env.SHELLWRAP_UPLOADS_PATH;
  }
  return storagePath || getDefaultStoragePath();
}

/**
 * 업로드 목록 읽기
 * 7일 지난 항목은 자동 정리
 */
export function loadUploads(): UploadEntry[] {
  const filePath = getStoragePath();

  if (!fs.existsSync(filePath)) {
    return [];
  }

  try {
    const content = fs.readFileSync(filePath, 'utf-8');
    const data: UploadsFile = JSON.parse(content);
    const now = Date.now();

    // 7일 지난 항목 필터링
    const valid = data.uploads.filter((entry) => {
      const createdAt = new Date(entry.createdAt).getTime();
      return now - createdAt < SEVEN_DAYS_MS;
    });

    // 정리된 항목이 있으면 파일 다시 저장
    if (valid.length !== data.uploads.length) {
      saveUploadsInternal(valid);
    }

    return valid;
  } catch {
    return [];
  }
}

/**
 * 업로드 추가
 */
export function addUpload(entry: UploadEntry): void {
  const uploads = loadUploads();

  // 같은 ID가 있으면 덮어쓰기
  const existing = uploads.findIndex((u) => u.id === entry.id);
  if (existing >= 0) {
    uploads[existing] = entry;
  } else {
    uploads.push(entry);
  }

  saveUploadsInternal(uploads);
}

/**
 * 업로드 제거
 */
export function removeUpload(id: string): boolean {
  const uploads = loadUploads();
  const filtered = uploads.filter((u) => u.id !== id);

  if (filtered.length === uploads.length) {
    return false; // 제거된 항목 없음
  }

  saveUploadsInternal(filtered);
  return true;
}

/**
 * ID로 업로드 찾기
 */
export function findUpload(id: string): UploadEntry | undefined {
  const uploads = loadUploads();
  return uploads.find((u) => u.id === id);
}

/**
 * 내부: 업로드 목록 저장
 */
function saveUploadsInternal(uploads: UploadEntry[]): void {
  const filePath = getStoragePath();
  const dir = path.dirname(filePath);

  // 디렉토리 생성
  if (!fs.existsSync(dir)) {
    fs.mkdirSync(dir, { recursive: true, mode: 0o700 });
  }

  const data: UploadsFile = { uploads };
  const content = JSON.stringify(data, null, 2);

  // 파일 쓰기 (권한 600)
  fs.writeFileSync(filePath, content, { mode: 0o600 });
}
