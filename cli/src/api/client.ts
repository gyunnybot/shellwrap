/**
 * API 클라이언트
 *
 * Node.js 기본 http/https 모듈 사용
 */

import * as http from 'node:http';
import * as https from 'node:https';
import { URL } from 'node:url';
import type { UploadResponse, StatusResponse } from './types.js';
import { ApiError, NetworkError } from './types.js';

/** 기본 서버 주소 */
const DEFAULT_API_URL = 'https://api.shellwrap.dev';

/** 서버 주소 가져오기 */
export function getApiUrl(): string {
  return process.env.SHELLWRAP_API_URL || DEFAULT_API_URL;
}

/** HTTP 요청 옵션 */
interface RequestOptions {
  method: 'GET' | 'POST' | 'DELETE';
  path: string;
  body?: string;
  headers?: Record<string, string>;
  timeout?: number;
}

/** HTTP 요청 보내기 */
async function request<T>(options: RequestOptions): Promise<T> {
  const baseUrl = getApiUrl();
  const url = new URL(options.path, baseUrl);
  const isHttps = url.protocol === 'https:';
  const httpModule = isHttps ? https : http;

  const requestOptions: http.RequestOptions = {
    hostname: url.hostname,
    port: url.port || (isHttps ? 443 : 80),
    path: url.pathname + url.search,
    method: options.method,
    headers: {
      'Content-Type': 'application/json',
      'User-Agent': 'shellwrap-cli/0.1.0',
      ...options.headers,
    },
    timeout: options.timeout || 30000,
  };

  return new Promise((resolve, reject) => {
    const req = httpModule.request(requestOptions, (res) => {
      let data = '';

      res.on('data', (chunk) => {
        data += chunk;
      });

      res.on('end', () => {
        const statusCode = res.statusCode || 0;

        // 204 No Content
        if (statusCode === 204) {
          resolve({} as T);
          return;
        }

        // 에러 응답
        if (statusCode >= 400) {
          let message = `HTTP ${statusCode}`;
          try {
            const parsed = JSON.parse(data);
            message = parsed.error || parsed.message || message;
          } catch {
            // JSON 파싱 실패 시 기본 메시지 사용
          }
          reject(new ApiError(statusCode, message));
          return;
        }

        // 성공 응답
        try {
          const parsed = JSON.parse(data);
          resolve(parsed as T);
        } catch (e) {
          reject(new Error('Invalid JSON response'));
        }
      });
    });

    req.on('error', (e) => {
      reject(new NetworkError(e.message));
    });

    req.on('timeout', () => {
      req.destroy();
      reject(new NetworkError('Request timeout'));
    });

    if (options.body) {
      req.write(options.body);
    }

    req.end();
  });
}

/**
 * 업로드 요청
 */
export async function uploadHistory(body: string): Promise<UploadResponse> {
  return request<UploadResponse>({
    method: 'POST',
    path: '/api/upload',
    body,
    timeout: 60000, // 업로드는 60초 타임아웃
  });
}

/**
 * 상태 조회
 */
export async function getStatus(id: string): Promise<StatusResponse> {
  return request<StatusResponse>({
    method: 'GET',
    path: `/api/status/${id}`,
  });
}

/**
 * 결과 삭제
 */
export async function deleteResult(id: string, deleteToken: string): Promise<void> {
  await request<void>({
    method: 'DELETE',
    path: `/api/result/${id}`,
    headers: {
      Authorization: `Bearer ${deleteToken}`,
    },
  });
}
