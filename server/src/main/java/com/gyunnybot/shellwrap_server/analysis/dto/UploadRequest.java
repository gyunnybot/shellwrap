package com.gyunnybot.shellwrap_server.analysis.dto;

import com.gyunnybot.shellwrap_server.analysis.domain.AliasCandidate;
import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/**
 * 업로드 API 요청 본문.
 */
public record UploadRequest(
        @NotBlank(message = "shell은 필수입니다")
        @Pattern(regexp = "^(bash|zsh)$", message = "shell은 bash 또는 zsh만 지원합니다")
        String shell,

        @NotBlank(message = "timezone은 필수입니다")
        String timezone,

        @NotNull(message = "normalizerVersion은 필수입니다")
        Integer normalizerVersion,

        @NotNull(message = "summary는 필수입니다")
        @Valid
        UploadSummary summary,

        @NotEmpty(message = "commands는 비어 있을 수 없습니다")
        List<@Valid CommandEntry> commands,

        List<String> notInstalledCommands,

        @Valid
        AliasCandidate alias
) {
    /**
     * 지원하는 normalizerVersion인지 확인.
     */
    public boolean isSupportedNormalizerVersion() {
        return normalizerVersion != null && normalizerVersion == 1;
    }
}
