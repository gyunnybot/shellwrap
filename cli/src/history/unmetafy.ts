/**
 * zsh metafy 디코딩
 *
 * zsh는 히스토리 파일에 특수 바이트를 저장할 때 "metafy" 방식을 사용한다.
 * 0x83 바이트를 만나면 다음 바이트를 XOR 0x20 해서 원래 바이트로 복원한다.
 *
 * 예: "갃" (U+AC03, UTF-8: 0xEA 0xB0 0x83)
 * - 저장: 0xEA 0xB0 0x83 0xA3 (0x83은 메타 표시, 0x83 XOR 0x20 = 0xA3)
 * - 복원: 0xEA 0xB0 0x83 = "갃"
 */

const META_CHAR = 0x83;

export interface UnmetafyResult {
  buffer: Buffer;
  /** 파일 끝에 0x83이 홀로 있어서 버린 횟수 */
  truncatedMetaCount: number;
}

/**
 * zsh metafy된 버퍼를 원래 바이트로 복원
 */
export function unmetafy(input: Buffer): UnmetafyResult {
  const output: number[] = [];
  let truncatedMetaCount = 0;
  let i = 0;

  while (i < input.length) {
    const byte = input[i];

    if (byte === META_CHAR) {
      // 다음 바이트가 있으면 XOR 0x20
      if (i + 1 < input.length) {
        output.push(input[i + 1] ^ 0x20);
        i += 2;
      } else {
        // 파일 끝에 0x83이 홀로 있으면 버림
        truncatedMetaCount++;
        i++;
      }
    } else {
      output.push(byte);
      i++;
    }
  }

  return {
    buffer: Buffer.from(output),
    truncatedMetaCount,
  };
}
