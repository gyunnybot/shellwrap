package com.gyunnybot.shellwrap_server.analysis.domain;

import java.util.List;

/**
 * 업로드된 데이터 (JSON 컬럼에 저장).
 * shell, timezone, normalizerVersion은 별도 컬럼으로 저장한다.
 */
public record UploadData(
        UploadSummary summary,
        List<CommandEntry> commands,
        List<String> notInstalledCommands,
        AliasCandidate alias
) {
}
