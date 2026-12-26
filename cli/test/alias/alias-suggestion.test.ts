import { describe, it, expect } from 'vitest';
import {
  calculateAliasSuggestion,
  formatAliasLine,
  getShellConfigInfo,
  type AliasSuggestionResult,
} from '../../src/alias/alias-suggestion.js';
import { generateAliasName } from '../../src/alias/alias-name.js';

describe('calculateAliasSuggestion', () => {
  const emptyInstalled = new Set<string>();
  const emptyHistory = new Set<string>();

  it('20자 이상, 10회 이상인 명령어를 후보로 선정', () => {
    const longCmd = 'docker compose -f dev.yml up -d'; // 31자
    const masked = Array(15).fill(longCmd);
    const normalized = Array(15).fill('docker compose -f <ARG> up -d');

    const result = calculateAliasSuggestion(masked, normalized, emptyInstalled, emptyHistory);

    expect(result).not.toBeNull();
    expect(result!.payload.count).toBe(15);
    expect(result!.payload.length).toBe(31);
  });

  it('[MASKED] 포함 명령어는 제외', () => {
    const maskedCmd = 'export API_KEY=[MASKED] && npm start'; // [MASKED] 포함
    const safeCmd = 'docker compose up -d --build'; // 30자, 안전

    const masked = [
      ...Array(20).fill(maskedCmd),
      ...Array(10).fill(safeCmd),
    ];
    const normalized = [
      ...Array(20).fill('export API_KEY=[MASKED] && npm start'),
      ...Array(10).fill('docker compose up -d --build'),
    ];

    const result = calculateAliasSuggestion(masked, normalized, emptyInstalled, emptyHistory);

    expect(result).not.toBeNull();
    expect(result!.local.originalCommand).toBe(safeCmd);
    expect(result!.local.originalCommand).not.toContain('[MASKED]');
  });

  it('줄바꿈이 있는 명령어는 후보 제외', () => {
    const multilineCmd = 'echo "hello\nworld" | cat'; // 줄바꿈 포함
    const singleLineCmd = 'npm run build --production'; // 27자

    const masked = [
      ...Array(20).fill(multilineCmd),
      ...Array(10).fill(singleLineCmd),
    ];
    const normalized = [
      ...Array(20).fill('echo <ARG> | cat'),
      ...Array(10).fill('npm run build --production'),
    ];

    const result = calculateAliasSuggestion(masked, normalized, emptyInstalled, emptyHistory);

    expect(result).not.toBeNull();
    expect(result!.local.originalCommand).toBe(singleLineCmd);
    expect(result!.local.originalCommand).not.toContain('\n');
  });

  it('글자 수 × 횟수가 가장 큰 것 선택', () => {
    const shortFrequent = 'npm run dev --watch --hot'; // 25자, 30회 → 750점
    const longRare = 'docker compose -f docker-compose.yml up'; // 40자, 10회 → 400점

    const masked = [
      ...Array(30).fill(shortFrequent),
      ...Array(10).fill(longRare),
    ];
    const normalized = [
      ...Array(30).fill('npm run dev --watch --hot'),
      ...Array(10).fill('docker compose -f <ARG> up'),
    ];

    const result = calculateAliasSuggestion(masked, normalized, emptyInstalled, emptyHistory);

    expect(result).not.toBeNull();
    expect(result!.local.originalCommand).toBe(shortFrequent);
    expect(result!.payload.count).toBe(30);
  });

  it('동점일 때 횟수가 많은 것 선택', () => {
    const cmd1 = 'aaaa bbbb cccc ddddd'; // 20자
    const cmd2 = 'xxxx yyyy zzzz wwwww'; // 20자

    // cmd1: 20자 × 10회 = 200점
    // cmd2: 20자 × 10회 = 200점 (동점)
    // cmd2가 횟수 같으면 사전순으로 cmd1(a로 시작) 선택
    const masked = [
      ...Array(10).fill(cmd1),
      ...Array(10).fill(cmd2),
    ];
    const normalized = [...masked];

    const result = calculateAliasSuggestion(masked, normalized, emptyInstalled, emptyHistory);

    expect(result).not.toBeNull();
    expect(result!.local.originalCommand).toBe(cmd1); // 사전순
  });

  it('후보가 없으면 null 반환', () => {
    const shortCmd = 'npm start'; // 10자 (20자 미만)
    const masked = Array(100).fill(shortCmd);
    const normalized = [...masked];

    const result = calculateAliasSuggestion(masked, normalized, emptyInstalled, emptyHistory);
    expect(result).toBeNull();
  });

  it('10회 미만이면 후보 아님', () => {
    const longCmd = 'docker compose up -d --build'; // 29자
    const masked = Array(9).fill(longCmd); // 9회
    const normalized = [...masked];

    const result = calculateAliasSuggestion(masked, normalized, emptyInstalled, emptyHistory);
    expect(result).toBeNull();
  });

  describe('결과 객체 구조', () => {
    it('payload에 originalCommand가 없음', () => {
      const cmd = 'docker compose up -d --build';
      const masked = Array(10).fill(cmd);
      const normalized = Array(10).fill('docker compose up -d --build');

      const result = calculateAliasSuggestion(masked, normalized, emptyInstalled, emptyHistory);

      expect(result).not.toBeNull();
      // payload에는 서버용 필드만 있음
      expect(result!.payload).toHaveProperty('command');
      expect(result!.payload).toHaveProperty('count');
      expect(result!.payload).toHaveProperty('length');
      expect(result!.payload).toHaveProperty('suggestedAlias');
      expect(result!.payload).not.toHaveProperty('originalCommand');
      expect(result!.payload).not.toHaveProperty('aliasLine');

      // local에는 터미널용 필드만 있음
      expect(result!.local).toHaveProperty('originalCommand');
      expect(result!.local).toHaveProperty('aliasLine');
    });
  });
});

describe('generateAliasName', () => {
  const emptyInstalled = new Set<string>();
  const emptyHistory = new Set<string>();

  it('명령어 + 서브커맨드 첫 글자로 이름 생성', () => {
    expect(generateAliasName('docker compose up', emptyInstalled, emptyHistory)).toBe('dcu');
    expect(generateAliasName('git commit', emptyInstalled, emptyHistory)).toBe('gc');
    expect(generateAliasName('kubectl get pods', emptyInstalled, emptyHistory)).toBe('kgp');
  });

  it('연결 명령 이름 생성', () => {
    // cd && npm run dev → c + nrd = cnrd
    expect(generateAliasName('cd <ARG> && npm run dev', emptyInstalled, emptyHistory)).toBe('cnrd');
    // git add && git commit → ga + gc = gagc
    expect(generateAliasName('git add <ARG> && git commit', emptyInstalled, emptyHistory)).toBe('gagc');
  });

  it('파이프 연결 명령 이름 생성', () => {
    // cat file | grep pattern → c + g = cg (최소 2글자)
    const name = generateAliasName('cat <ARG> | grep <ARG>', emptyInstalled, emptyHistory);
    expect(name.length).toBeGreaterThanOrEqual(2);
    expect(name).toMatch(/^c.*g/); // c로 시작, g 포함
  });

  it('최소 2글자 이상', () => {
    // 한 글자 명령어
    const name = generateAliasName('ls', emptyInstalled, emptyHistory);
    expect(name.length).toBeGreaterThanOrEqual(2);
  });

  it('설치된 명령어와 충돌 시 다른 이름 선택', () => {
    const installed = new Set(['dcu']); // dcu가 이미 있음
    const name = generateAliasName('docker compose up', installed, emptyHistory);
    expect(name).not.toBe('dcu');
    expect(name.length).toBeGreaterThanOrEqual(2);
  });

  it('셸 내장 명령과 충돌 시 다른 이름 선택', () => {
    // 'cd'는 셸 내장 명령
    const name = generateAliasName('cd', emptyInstalled, emptyHistory);
    expect(name).not.toBe('cd');
  });

  it('히스토리 명령어 이름과 충돌 시 다른 이름 선택 (gc 같은 oh-my-zsh 별칭)', () => {
    const history = new Set(['gc', 'gst', 'gco']); // oh-my-zsh 별칭들
    const name = generateAliasName('git commit', emptyInstalled, history);
    expect(name).not.toBe('gc');
    expect(name.length).toBeGreaterThanOrEqual(2);
  });

  it('sudo, env 등 앞단어 건너뜀', () => {
    expect(generateAliasName('sudo docker compose up', emptyInstalled, emptyHistory)).toBe('dcu');
    expect(generateAliasName('env VAR=val npm start', emptyInstalled, emptyHistory)).toBe('ns');
  });
});

describe('formatAliasLine', () => {
  it('일반 명령어 포맷', () => {
    const line = formatAliasLine('dcu', 'docker compose up');
    expect(line).toBe("alias dcu='docker compose up'");
  });

  it('작은따옴표 포함 명령어 이스케이프', () => {
    const line = formatAliasLine('eh', "echo 'hello world'");
    expect(line).toBe("alias eh='echo '\\''hello world'\\'''");
  });

  it('큰따옴표 포함 명령어는 그대로', () => {
    const line = formatAliasLine('gc', 'git commit -m "fix bug"');
    expect(line).toBe('alias gc=\'git commit -m "fix bug"\'');
  });

  it('복합 따옴표 처리', () => {
    const line = formatAliasLine('cmd', "echo 'it'\\''s \"quoted\"'");
    // 이미 이스케이프된 것도 추가 처리
    expect(line).toContain('alias cmd=');
  });
});

describe('getShellConfigInfo', () => {
  it('zsh → ~/.zshrc', () => {
    const info = getShellConfigInfo('zsh');
    expect(info.shell).toBe('zsh');
    expect(info.file).toBe('~/.zshrc');
    expect(info.sourceCommand).toBe('source ~/.zshrc');
  });

  it('Linux + bash → ~/.bashrc', () => {
    const info = getShellConfigInfo('bash', 'linux');
    expect(info.shell).toBe('bash');
    expect(info.file).toBe('~/.bashrc');
    expect(info.sourceCommand).toBe('source ~/.bashrc');
  });

  it('macOS + bash → ~/.bash_profile', () => {
    const info = getShellConfigInfo('bash', 'darwin');
    expect(info.shell).toBe('bash');
    expect(info.file).toBe('~/.bash_profile');
    expect(info.sourceCommand).toBe('source ~/.bash_profile');
  });
});
