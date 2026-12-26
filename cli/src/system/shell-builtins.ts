/**
 * 셸 내장 명령 및 예약어 목록
 *
 * bash 또는 zsh의 내장 명령과 예약어 (합집합)
 * PATH 확인 없이 "설치됨"으로 판단한다.
 */

export const SHELL_BUILTINS = new Set([
  // ===== 예약어 (Reserved Words) =====
  'if', 'then', 'else', 'elif', 'fi',
  'for', 'while', 'until', 'do', 'done',
  'case', 'esac', 'select',
  'function', 'time', 'coproc',
  '{', '}', '!', '[[', ']]',

  // ===== 공통 내장 명령 =====
  // 디렉토리
  'cd', 'pwd', 'pushd', 'popd', 'dirs',
  // 출력
  'echo', 'printf', 'print',
  // 변수/환경
  'export', 'set', 'unset', 'declare', 'local', 'readonly', 'typeset',
  // 소스/실행
  'source', '.', 'eval', 'exec', 'command', 'builtin',
  // 히스토리/별칭
  'history', 'alias', 'unalias', 'hash', 'type',
  // 흐름 제어
  'exit', 'return', 'break', 'continue',
  // 작업 제어
  'bg', 'fg', 'jobs', 'kill', 'wait', 'disown', 'suspend',
  // 조건/테스트
  'test', '[', 'true', 'false', ':',
  // 입출력
  'read', 'mapfile', 'readarray',
  // 기타
  'shift', 'getopts', 'trap', 'times', 'ulimit', 'umask', 'let',
  'enable', 'shopt', 'setopt',
  // 완성
  'compgen', 'complete', 'compopt',

  // ===== zsh 전용 =====
  'whence', 'where', 'which', 'functions', 'rehash',
  'noglob', 'nocorrect',
  'bindkey', 'zle', 'compdef', 'unsetopt',
  'fc', 'emulate', 'zmodload', 'r', 'autoload',

  // ===== bash 전용 =====
  'help', 'bind', 'logout', 'caller',
]);
