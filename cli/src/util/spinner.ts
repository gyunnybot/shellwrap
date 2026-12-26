/**
 * 터미널 스피너
 *
 * 분석 중 표시에 사용
 */

const SPINNER_FRAMES = ['⠋', '⠙', '⠹', '⠸', '⠼', '⠴', '⠦', '⠧', '⠇', '⠏'];
const FRAME_INTERVAL = 80;

export interface Spinner {
  start(text: string): void;
  update(text: string): void;
  stop(finalText?: string): void;
}

/**
 * TTY용 스피너 생성
 */
export function createSpinner(): Spinner {
  let frameIndex = 0;
  let intervalId: ReturnType<typeof setInterval> | null = null;
  let currentText = '';

  const isTTY = process.stdout.isTTY === true;

  return {
    start(text: string): void {
      currentText = text;

      if (!isTTY) {
        // 비TTY: 줄 단위 출력
        console.log(text);
        return;
      }

      // 첫 프레임 출력
      process.stdout.write(`${SPINNER_FRAMES[frameIndex]} ${currentText}`);

      // 애니메이션 시작
      intervalId = setInterval(() => {
        frameIndex = (frameIndex + 1) % SPINNER_FRAMES.length;
        // 커서를 줄 시작으로 이동하고 덮어쓰기
        process.stdout.write(`\r${SPINNER_FRAMES[frameIndex]} ${currentText}`);
      }, FRAME_INTERVAL);
    },

    update(text: string): void {
      currentText = text;

      if (!isTTY) {
        console.log(text);
        return;
      }

      // 현재 줄 지우고 새 텍스트
      process.stdout.write(`\r${SPINNER_FRAMES[frameIndex]} ${currentText}`);
    },

    stop(finalText?: string): void {
      if (intervalId) {
        clearInterval(intervalId);
        intervalId = null;
      }

      if (!isTTY) {
        if (finalText) {
          console.log(finalText);
        }
        return;
      }

      // 현재 줄 지우기
      process.stdout.write('\r\x1b[K');

      if (finalText) {
        console.log(finalText);
      }
    },
  };
}
