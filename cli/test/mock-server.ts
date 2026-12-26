/**
 * 테스트용 가짜 서버
 *
 * Node.js 기본 http 모듈만 사용
 */

import * as http from 'node:http';

/** 서버 동작 모드 */
export type MockServerMode =
  | 'normal' // 2번 pending 후 completed
  | 'failed' // 2번 pending 후 failed
  | 'slow' // 계속 pending (타임아웃 테스트용)
  | 'rate-limited' // 429 반환
  | 'bad-request' // 400 반환
  | 'payload-too-large' // 413 반환
  | 'delete-not-found' // DELETE 시 404 반환
  | 'delete-forbidden'; // DELETE 시 403 반환

/** 가짜 서버 설정 */
export interface MockServerConfig {
  mode: MockServerMode;
  port?: number;
}

/** 서버 인스턴스 */
export interface MockServer {
  url: string;
  port: number;
  close: () => Promise<void>;
  getCallCount: () => number;
  resetCallCount: () => void;
  getLastRequestBody: () => string;
}

/**
 * 가짜 서버 시작
 */
export async function startMockServer(config: MockServerConfig): Promise<MockServer> {
  const port = config.port || 0; // 0이면 랜덤 포트
  let callCount = 0;
  let statusCallCount = 0;
  let lastRequestBody = '';

  const server = http.createServer((req, res) => {
    callCount++;

    // CORS 헤더
    res.setHeader('Access-Control-Allow-Origin', '*');
    res.setHeader('Content-Type', 'application/json');

    // 요청 본문 수집
    let body = '';
    req.on('data', (chunk) => {
      body += chunk;
    });

    req.on('end', () => {
      const url = req.url || '';
      const method = req.method || 'GET';

      // POST /api/upload
      if (method === 'POST' && url === '/api/upload') {
        if (config.mode === 'rate-limited') {
          res.writeHead(429);
          res.end(JSON.stringify({ error: 'Too many requests' }));
          return;
        }

        if (config.mode === 'bad-request') {
          res.writeHead(400);
          res.end(JSON.stringify({ error: 'Bad request' }));
          return;
        }

        if (config.mode === 'payload-too-large') {
          res.writeHead(413);
          res.end(JSON.stringify({ error: 'Payload too large' }));
          return;
        }

        // 요청 본문을 저장 (테스트에서 검증용)
        lastRequestBody = body;

        statusCallCount = 0; // 상태 조회 카운터 리셋

        res.writeHead(202);
        res.end(JSON.stringify({
          id: 'mock1234567890ab',
          url: `http://localhost:${actualPort}/r/mock1234567890ab`,
          status: 'pending',
          deleteToken: 'dt_mock_token_123',
        }));
        return;
      }

      // GET /api/status/:id
      if (method === 'GET' && url.startsWith('/api/status/')) {
        statusCallCount++;

        if (config.mode === 'slow') {
          res.writeHead(200);
          res.end(JSON.stringify({
            id: url.split('/').pop(),
            status: 'pending',
          }));
          return;
        }

        if (config.mode === 'failed') {
          if (statusCallCount < 3) {
            res.writeHead(200);
            res.end(JSON.stringify({
              id: url.split('/').pop(),
              status: 'pending',
            }));
          } else {
            res.writeHead(200);
            res.end(JSON.stringify({
              id: url.split('/').pop(),
              status: 'failed',
              error: 'Analysis failed: test error',
            }));
          }
          return;
        }

        // normal mode
        if (statusCallCount < 3) {
          res.writeHead(200);
          res.end(JSON.stringify({
            id: url.split('/').pop(),
            status: 'pending',
          }));
        } else {
          res.writeHead(200);
          res.end(JSON.stringify({
            id: url.split('/').pop(),
            status: 'completed',
            url: `http://localhost:${actualPort}/r/${url.split('/').pop()}`,
          }));
        }
        return;
      }

      // DELETE /api/result/:id
      if (method === 'DELETE' && url.startsWith('/api/result/')) {
        if (config.mode === 'delete-not-found') {
          res.writeHead(404);
          res.end(JSON.stringify({ error: 'Not found' }));
          return;
        }

        if (config.mode === 'delete-forbidden') {
          res.writeHead(403);
          res.end(JSON.stringify({ error: 'Forbidden' }));
          return;
        }

        const auth = req.headers.authorization;

        if (!auth || !auth.startsWith('Bearer ')) {
          res.writeHead(403);
          res.end(JSON.stringify({ error: 'Missing token' }));
          return;
        }

        const token = auth.slice(7);
        if (token !== 'dt_mock_token_123') {
          res.writeHead(403);
          res.end(JSON.stringify({ error: 'Invalid token' }));
          return;
        }

        res.writeHead(204);
        res.end();
        return;
      }

      // 404
      res.writeHead(404);
      res.end(JSON.stringify({ error: 'Not found' }));
    });
  });

  let actualPort: number;

  await new Promise<void>((resolve, reject) => {
    server.listen(port, () => {
      const addr = server.address();
      if (typeof addr === 'object' && addr !== null) {
        actualPort = addr.port;
      }
      resolve();
    });
    server.on('error', reject);
  });

  return {
    url: `http://localhost:${actualPort!}`,
    port: actualPort!,
    close: () => new Promise((resolve) => server.close(() => resolve())),
    getCallCount: () => callCount,
    resetCallCount: () => { callCount = 0; statusCallCount = 0; lastRequestBody = ''; },
    getLastRequestBody: () => lastRequestBody,
  };
}
