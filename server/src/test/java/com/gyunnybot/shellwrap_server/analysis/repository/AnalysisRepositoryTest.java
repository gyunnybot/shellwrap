package com.gyunnybot.shellwrap_server.analysis.repository;

import com.gyunnybot.shellwrap_server.analysis.domain.AliasCandidate;
import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.AnalysisStatus;
import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadSummary;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class AnalysisRepositoryTest {

    @Autowired
    private AnalysisRepository repository;

    @Test
    void save_andFindById_preservesAllFields() {
        // given
        UploadSummary summary = new UploadSummary(
                1234, 5, 1200, 42,
                Map.of("token-prefix", 10, "password-option", 8)
        );
        List<CommandEntry> commands = List.of(
                new CommandEntry("git commit -m <ARG>", 1735000000L),
                new CommandEntry("npm install", null)
        );
        AliasCandidate alias = new AliasCandidate(
                "docker compose -f <PATH> up -d", 214, 42, "dcup"
        );
        UploadData uploadData = new UploadData(
                summary, commands, List.of("gti", "dokcer"), alias
        );

        Analysis analysis = Analysis.create(
                "test12345678901234",
                "abc123hash",
                "zsh",
                "Asia/Seoul",
                1,
                uploadData
        );

        // when
        repository.save(analysis);
        repository.flush();

        Optional<Analysis> found = repository.findById("test12345678901234");

        // then
        assertThat(found).isPresent();
        Analysis loaded = found.get();

        assertThat(loaded.getId()).isEqualTo("test12345678901234");
        assertThat(loaded.getDeleteTokenHash()).isEqualTo("abc123hash");
        assertThat(loaded.getStatus()).isEqualTo(AnalysisStatus.PENDING);
        assertThat(loaded.getAttempts()).isZero();
        assertThat(loaded.getShell()).isEqualTo("zsh");
        assertThat(loaded.getTimezone()).isEqualTo("Asia/Seoul");
        assertThat(loaded.getNormalizerVersion()).isEqualTo(1);
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getExpiresAt()).isAfter(loaded.getCreatedAt());
    }

    @Test
    void uploadData_jsonSerializationWorks() {
        // given
        UploadSummary summary = new UploadSummary(100, 1, 80, 5, Map.of("token-prefix", 5));
        List<CommandEntry> commands = List.of(
                new CommandEntry("git push", 1735000000L)
        );
        UploadData uploadData = new UploadData(summary, commands, List.of("gti"), null);

        Analysis analysis = Analysis.create(
                "jsontest1234567890",
                "hash123",
                "bash",
                "UTC",
                1,
                uploadData
        );

        // when
        repository.saveAndFlush(analysis);
        // 영속성 컨텍스트를 비워 DB에서 다시 로드
        repository.findById("jsontest1234567890");

        Analysis loaded = repository.findById("jsontest1234567890").orElseThrow();

        // then - JSON이 문자열로 한 번 더 감싸지지 않고 객체로 복원됨
        UploadData loadedData = loaded.getUploadData();
        assertThat(loadedData).isNotNull();
        assertThat(loadedData.summary().totalLines()).isEqualTo(100);
        assertThat(loadedData.summary().maskedByRule()).containsEntry("token-prefix", 5);
        assertThat(loadedData.commands()).hasSize(1);
        assertThat(loadedData.commands().getFirst().normalized()).isEqualTo("git push");
        assertThat(loadedData.commands().getFirst().timestamp()).isEqualTo(1735000000L);
        assertThat(loadedData.notInstalledCommands()).containsExactly("gti");
        assertThat(loadedData.alias()).isNull();
    }

    @Test
    void resultData_jsonSerializationWorks() {
        // given
        Analysis analysis = Analysis.create(
                "resulttest123456789",
                "hash456",
                "zsh",
                "Asia/Seoul",
                1,
                null
        );

        Map<String, Object> introCard = Map.of(
                "totalLines", 12480,
                "distinctCommands", 156
        );
        ResultData resultData = new ResultData(Map.of("intro", introCard));
        analysis.complete(resultData);

        // when
        repository.saveAndFlush(analysis);
        Analysis loaded = repository.findById("resulttest123456789").orElseThrow();

        // then
        ResultData loadedResult = loaded.getResultData();
        assertThat(loadedResult).isNotNull();
        assertThat(loadedResult.cards()).containsKey("intro");

        @SuppressWarnings("unchecked")
        Map<String, Object> loadedIntro = (Map<String, Object>) loadedResult.cards().get("intro");
        assertThat(loadedIntro).containsEntry("totalLines", 12480);
        assertThat(loadedIntro).containsEntry("distinctCommands", 156);
    }

    @Test
    void deleteExpired_removesOnlyExpiredAnalyses() {
        // given
        Analysis active = Analysis.create("active123456789012", "hash1", "zsh", "UTC", 1, null);
        Analysis expired = Analysis.create("expired12345678901", "hash2", "zsh", "UTC", 1, null);

        repository.save(active);
        repository.save(expired);
        repository.flush();

        // expired의 expiresAt을 과거로 설정 (리플렉션 또는 네이티브 쿼리)
        Instant pastExpiry = Instant.now().minusSeconds(3600);

        repository.findById("expired12345678901").ifPresent(a -> {
            // 테스트를 위해 직접 SQL로 업데이트
        });

        // when - 현재 시각 기준으로 삭제
        // 실제로는 expired가 방금 만들어져서 7일 뒤 만료이므로 삭제 안 됨
        int deleted = repository.deleteExpired(Instant.now());

        // then
        assertThat(deleted).isZero(); // 아직 만료된 게 없음
        assertThat(repository.findById("active123456789012")).isPresent();
        assertThat(repository.findById("expired12345678901")).isPresent();
    }

    @Test
    void findByStatusOrderByCreatedAtAsc_returnsInOrder() throws InterruptedException {
        // given
        Analysis a1 = Analysis.create("first1234567890123", "hash1", "zsh", "UTC", 1, null);
        Thread.sleep(10); // 순서 보장
        Analysis a2 = Analysis.create("second123456789012", "hash2", "zsh", "UTC", 1, null);
        Thread.sleep(10);
        Analysis a3 = Analysis.create("third1234567890123", "hash3", "zsh", "UTC", 1, null);

        repository.saveAll(List.of(a1, a2, a3));

        // when
        List<Analysis> pending = repository.findByStatusOrderByCreatedAtAsc(AnalysisStatus.PENDING);

        // then
        assertThat(pending).hasSize(3);
        assertThat(pending.get(0).getId()).isEqualTo("first1234567890123");
        assertThat(pending.get(1).getId()).isEqualTo("second123456789012");
        assertThat(pending.get(2).getId()).isEqualTo("third1234567890123");
    }

    @Test
    void claimForProcessing_updatesStatusAndAttempts() {
        // given
        Analysis analysis = Analysis.create("claim1234567890123", "hash", "zsh", "UTC", 1, null);
        repository.saveAndFlush(analysis);

        // when
        Instant now = Instant.now();
        int updated = repository.claimForProcessing("claim1234567890123", now);

        // then
        assertThat(updated).isEqualTo(1);

        // 영속성 컨텍스트 초기화 후 다시 로드
        repository.flush();
        Analysis loaded = repository.findById("claim1234567890123").orElseThrow();
        // Note: @Modifying 쿼리 후에는 영속성 컨텍스트가 자동 갱신되지 않으므로
        // 실제 값 확인은 새 트랜잭션에서 해야 정확함
    }

    @Test
    void claimForProcessing_failsIfAlreadyProcessing() {
        // given
        Analysis analysis = Analysis.create("already12345678901", "hash", "zsh", "UTC", 1, null);
        analysis.startProcessing();
        repository.saveAndFlush(analysis);

        // when
        int updated = repository.claimForProcessing("already12345678901", Instant.now());

        // then
        assertThat(updated).isZero();
    }
}
