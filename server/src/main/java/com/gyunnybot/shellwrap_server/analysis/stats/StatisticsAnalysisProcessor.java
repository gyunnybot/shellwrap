package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.AliasCandidate;
import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.service.AnalysisException;
import com.gyunnybot.shellwrap_server.analysis.service.AnalysisProcessor;
import com.gyunnybot.shellwrap_server.analysis.stats.card.BusiestCard;
import com.gyunnybot.shellwrap_server.analysis.stats.card.IntroCard;
import com.gyunnybot.shellwrap_server.analysis.stats.card.SequenceCard;
import com.gyunnybot.shellwrap_server.analysis.stats.card.Top5Card;
import com.gyunnybot.shellwrap_server.analysis.stats.card.TypoCard;
import com.gyunnybot.shellwrap_server.analysis.stats.card.TypeCard;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 실제 통계 계산을 수행하는 AnalysisProcessor.
 * PlaceholderAnalysisProcessor를 대체한다.
 */
@Component
@Primary
public class StatisticsAnalysisProcessor implements AnalysisProcessor {

    /**
     * 카드 계산 최소 줄 수. 이 미만이면 카드를 계산하지 않는다.
     */
    private static final int MIN_LINES = 100;

    private final IntroCardCalculator introCalculator = new IntroCardCalculator();
    private final Top5CardCalculator top5Calculator = new Top5CardCalculator();
    private final BusiestCardCalculator busiestCalculator = new BusiestCardCalculator();
    private final TypoCardCalculator typoCalculator = new TypoCardCalculator();
    private final TypeCardCalculator typeCalculator = new TypeCardCalculator();
    private final SequenceCardCalculator sequenceCalculator = new SequenceCardCalculator();

    @Override
    public ResultData process(Analysis analysis) throws AnalysisException {
        UploadData uploadData = analysis.getUploadData();
        if (uploadData == null) {
            throw new AnalysisException("업로드 데이터가 없습니다");
        }

        List<CommandEntry> commands = uploadData.commands();
        if (commands == null || commands.isEmpty()) {
            throw new AnalysisException("명령어 데이터가 없습니다");
        }

        ZoneId zoneId;
        try {
            zoneId = ZoneId.of(analysis.getTimezone());
        } catch (Exception e) {
            // 검증 단계에서 걸러졌어야 하지만, 안전장치
            throw new AnalysisException("유효하지 않은 시간대: " + analysis.getTimezone());
        }

        int totalLines = uploadData.summary() != null ? uploadData.summary().totalLines() : commands.size();

        // 전체 최소 조건: 100줄 미만이면 카드를 계산하지 않음
        if (totalLines < MIN_LINES) {
            return createInsufficientDataResult(totalLines);
        }

        // 명령어별 횟수 계산 (여러 카드에서 재사용)
        Map<String, Integer> commandCounts = top5Calculator.getCommandCounts(commands);

        // 카드 계산
        Map<String, Object> cards = new HashMap<>();

        // 카드 1: 인트로 (항상 표시)
        IntroCard intro = introCalculator.calculate(commands, totalLines, zoneId);
        cards.put("intro", intro);

        // 카드 2: TOP 5 (항상 표시)
        Top5Card top5 = top5Calculator.calculate(commands);
        cards.put("top5", top5.items());

        // 카드 3: 가장 바빴던 시간 (조건 미충족 시 null)
        BusiestCard busiest = busiestCalculator.calculate(commands, zoneId);
        cards.put("busiest", busiest);

        // 카드 4: 오타 (조건 미충족 시 null)
        List<String> notInstalled = uploadData.notInstalledCommands();
        TypoCard typo = typoCalculator.calculate(commandCounts, notInstalled);
        cards.put("typo", typo);

        // 카드 5: 반복 (조건 미충족 시 null)
        List<SequenceCard> sequences = sequenceCalculator.calculate(commands, analysis.getTimezone());
        // 첫 번째 묶음만 저장 (카드 표시용), 나머지는 목록용
        cards.put("sequence", sequences != null && !sequences.isEmpty() ? sequences.get(0) : null);
        cards.put("sequences", sequences); // 전체 목록 (상위 3개)

        // 카드 6: 단축키 (CLI가 계산, 서버는 검증 후 저장)
        cards.put("alias", validateAlias(uploadData.alias()));

        // 카드 7: 개발자 유형 (조건 미충족 시 null)
        TypeCard type = typeCalculator.calculate(commandCounts);
        cards.put("type", type);

        return new ResultData(cards);
    }

    /**
     * alias 검증: 유효하지 않으면 null 반환 (업로드는 거부하지 않음)
     *
     * <ul>
     *   <li>suggestedAlias: 영문 소문자+숫자 2~10자</li>
     *   <li>count, length: 양수</li>
     *   <li>command: 비어있지 않음</li>
     * </ul>
     */
    private AliasCandidate validateAlias(AliasCandidate alias) {
        if (alias == null) {
            return null;
        }

        // command 검증
        if (alias.command() == null || alias.command().isBlank()) {
            return null;
        }

        // count, length 검증 (양수)
        if (alias.count() <= 0 || alias.length() <= 0) {
            return null;
        }

        // suggestedAlias 검증 (영문 소문자+숫자 2~10자)
        String suggested = alias.suggestedAlias();
        if (suggested == null || suggested.length() < 2 || suggested.length() > 10) {
            return null;
        }
        if (!suggested.matches("^[a-z0-9]+$")) {
            return null;
        }

        return alias;
    }

    /**
     * 줄 수가 부족할 때 반환할 결과.
     * 모든 카드를 null로 설정하고, 메타 정보만 포함한다.
     */
    private ResultData createInsufficientDataResult(int totalLines) {
        Map<String, Object> cards = new HashMap<>();
        cards.put("intro", null);
        cards.put("top5", null);
        cards.put("busiest", null);
        cards.put("typo", null);
        cards.put("sequence", null);
        cards.put("sequences", null);
        cards.put("alias", null);
        cards.put("type", null);
        cards.put("_insufficient", true);
        cards.put("_totalLines", totalLines);
        cards.put("_minRequired", MIN_LINES);
        return new ResultData(cards);
    }
}
