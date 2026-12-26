/**
 * API 타입 정의 (api-spec.md 기준)
 */

/** 업로드 응답 */
export interface UploadResponse {
  id: string;
  url: string;
  status: 'pending';
  deleteToken: string;
}

/** 상태 조회 응답 */
export interface StatusResponse {
  id: string;
  status: 'pending' | 'completed' | 'failed';
  url?: string;
  error?: string;
}

/** API 에러 */
export class ApiError extends Error {
  constructor(
    public statusCode: number,
    message: string
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

/** 네트워크 에러 */
export class NetworkError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'NetworkError';
  }
}
