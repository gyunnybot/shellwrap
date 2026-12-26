#!/usr/bin/env node
/**
 * 테스트용 가짜 서버
 *
 * 실행: node scripts/mock-server.js
 * 테스트: SHELLWRAP_API_URL=http://localhost:3456 node dist/cli.js upload --file test/fixtures/fake-history-upload.txt --shell zsh
 */

const http = require('node:http');

const PORT = 3456;
let statusCallCount = 0;

const server = http.createServer((req, res) => {
  res.setHeader('Content-Type', 'application/json');

  let body = '';
  req.on('data', (chunk) => { body += chunk; });

  req.on('end', () => {
    const url = req.url || '';
    const method = req.method || 'GET';

    console.log(`${method} ${url}`);

    // POST /api/upload
    if (method === 'POST' && url === '/api/upload') {
      statusCallCount = 0;
      res.writeHead(202);
      res.end(JSON.stringify({
        id: 'a8f3k2x9p1m7n4b6',
        url: `http://localhost:${PORT}/r/a8f3k2x9p1m7n4b6`,
        status: 'pending',
        deleteToken: 'dt_7f3a9c2e1b4d8f6a',
      }));
      return;
    }

    // GET /api/status/:id
    if (method === 'GET' && url.startsWith('/api/status/')) {
      statusCallCount++;
      const id = url.split('/').pop();

      // 처음 2번은 pending, 3번째부터 completed
      if (statusCallCount < 3) {
        console.log(`  → pending (${statusCallCount}/3)`);
        res.writeHead(200);
        res.end(JSON.stringify({ id, status: 'pending' }));
      } else {
        console.log(`  → completed`);
        res.writeHead(200);
        res.end(JSON.stringify({
          id,
          status: 'completed',
          url: `http://localhost:${PORT}/r/${id}`,
        }));
      }
      return;
    }

    // DELETE /api/result/:id
    if (method === 'DELETE' && url.startsWith('/api/result/')) {
      const auth = req.headers.authorization;
      if (!auth || !auth.startsWith('Bearer ')) {
        res.writeHead(403);
        res.end(JSON.stringify({ error: 'Missing token' }));
        return;
      }
      console.log(`  → deleted`);
      res.writeHead(204);
      res.end();
      return;
    }

    res.writeHead(404);
    res.end(JSON.stringify({ error: 'Not found' }));
  });
});

server.listen(PORT, () => {
  console.log(`Mock server running at http://localhost:${PORT}`);
  console.log('');
  console.log('Test commands:');
  console.log(`  SHELLWRAP_API_URL=http://localhost:${PORT} node dist/cli.js upload --file test/fixtures/fake-history-upload.txt --shell zsh`);
  console.log(`  SHELLWRAP_API_URL=http://localhost:${PORT} node dist/cli.js delete <id>`);
  console.log('');
});
