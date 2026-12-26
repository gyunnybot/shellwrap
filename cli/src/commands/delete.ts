/**
 * shellwrap delete 명령어
 *
 * 업로드한 결과를 삭제한다.
 */

import { Command } from 'commander';
import { deleteResult, getApiUrl } from '../api/client.js';
import { ApiError, NetworkError } from '../api/types.js';
import { loadUploads, findUpload, removeUpload } from '../storage/uploads.js';

/** 날짜 포맷 */
function formatDate(isoString: string): string {
  const date = new Date(isoString);
  return date.toLocaleString('ko-KR', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

/** 업로드 목록 출력 */
function printUploadList(): void {
  const uploads = loadUploads();

  if (uploads.length === 0) {
    console.log('저장된 업로드가 없어요.');
    console.log('shellwrap upload 로 먼저 업로드하세요.');
    return;
  }

  console.log('저장된 업로드 목록:\n');
  console.log('ID                 업로드 시각              링크');
  console.log('────────────────── ──────────────────────── ─────────────────────────────────────────');

  for (const upload of uploads) {
    const date = formatDate(upload.createdAt);
    // ID는 최대 18자까지만 표시
    const shortId = upload.id.length > 18 ? upload.id.slice(0, 15) + '...' : upload.id.padEnd(18);
    console.log(`${shortId} ${date.padEnd(24)} ${upload.url}`);
  }

  console.log('\n삭제하려면: shellwrap delete <id>');
}

export const deleteCommand = new Command('delete')
  .description('Delete uploaded result')
  .argument('[id]', 'Upload ID to delete')
  .action(async (id?: string) => {
    // ID 없이 실행하면 목록 출력
    if (!id) {
      printUploadList();
      return;
    }

    // ID로 토큰 찾기
    const upload = findUpload(id);

    if (!upload) {
      console.error(`ID "${id}"를 찾을 수 없어요.`);
      console.error('shellwrap delete 로 저장된 업로드 목록을 확인하세요.');
      process.exit(1);
    }

    console.log(`삭제 중... (${id})`);

    try {
      await deleteResult(id, upload.deleteToken);

      // 성공 - 로컬에서 제거
      removeUpload(id);
      console.log('✓ 삭제되었어요.');
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.statusCode === 404) {
          // 이미 없음 - 로컬에서 제거
          removeUpload(id);
          console.log('이미 삭제되었거나 만료되었어요.');
          return;
        }

        if (error.statusCode === 403) {
          console.error('❌ 삭제 토큰이 맞지 않아요.');
          console.error('   다른 컴퓨터에서 업로드했거나 토큰이 손상되었어요.');
          process.exit(1);
        }

        console.error(`❌ 서버 오류: ${error.message}`);
        process.exit(1);
      }

      if (error instanceof NetworkError) {
        console.error('❌ 서버에 연결할 수 없어요.');
        console.error(`   서버 주소: ${getApiUrl()}`);
        console.error('   인터넷 연결을 확인하고 다시 시도하세요.');
        process.exit(1);
      }

      throw error;
    }
  });
