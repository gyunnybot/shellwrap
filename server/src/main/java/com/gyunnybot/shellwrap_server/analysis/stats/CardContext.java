package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * 카드 계산에 필요한 컨텍스트.
 * 여러 카드 계산기가 공유하는 데이터를 담는다.
 *
 * @param commands       명령어 목록
 * @param totalLines     전체 줄 수 (summary.totalLines)
 * @param zoneId         사용자 시간대
 * @param commandCounts  명령어별 횟수 (Top5CardCalculator에서 계산)
 * @param notInstalled   설치되지 않은 명령어 목록
 * @param alias          단축키 후보 (CLI가 계산)
 */
public record CardContext(
        List<CommandEntry> commands,
        int totalLines,
        ZoneId zoneId,
        Map<String, Integer> commandCounts,
        List<String> notInstalled,
        Object alias
) {
    /**
     * UploadData와 ZoneId로부터 CardContext를 생성한다.
     */
    public static CardContext from(UploadData uploadData, ZoneId zoneId, Map<String, Integer> commandCounts) {
        int totalLines = uploadData.summary() != null
                ? uploadData.summary().totalLines()
                : uploadData.commands().size();

        return new CardContext(
                uploadData.commands(),
                totalLines,
                zoneId,
                commandCounts,
                uploadData.notInstalledCommands(),
                uploadData.alias()
        );
    }
}
