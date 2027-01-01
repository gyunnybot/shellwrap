package com.gyunnybot.shellwrap_server.analysis.controller;

import com.gyunnybot.shellwrap_server.analysis.domain.AliasCandidate;
import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadSummary;
import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import com.gyunnybot.shellwrap_server.analysis.service.AnalysisQueueService;
import com.gyunnybot.shellwrap_server.analysis.support.DeleteTokenGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AnalysisControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnalysisRepository repository;

    @Autowired
    private AnalysisQueueService queueService;

    @Autowired
    private DeleteTokenGenerator tokenGenerator;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void upload_validRequest_returns202WithCorrectFields() throws Exception {
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 5,
                        "timedLines": 80,
                        "maskedItems": 10,
                        "maskedByRule": {"token-prefix": 5}
                    },
                    "commands": [
                        {"normalized": "git commit -m <ARG>", "timestamp": 1735000000}
                    ],
                    "notInstalledCommands": ["gti"],
                    "alias": {
                        "command": "docker compose up",
                        "count": 50,
                        "length": 20,
                        "suggestedAlias": "dcu"
                    }
                }
                """;

        mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.id", hasLength(20)))
                .andExpect(jsonPath("$.url", startsWith("http://localhost:8080/r/")))
                .andExpect(jsonPath("$.status").value("pending"))
                .andExpect(jsonPath("$.deleteToken", startsWith("dt_")));

        // DB에 저장되었는지 확인
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void upload_validRequest_dbDoesNotContainPlainToken() throws Exception {
        String requestBody = """
                {
                    "shell": "bash",
                    "timezone": "UTC",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [
                        {"normalized": "ls", "timestamp": null}
                    ]
                }
                """;

        var result = mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        // 응답에서 deleteToken 추출
        assertThat(responseBody).contains("\"deleteToken\":\"dt_");

        // DB의 토큰 해시가 원문과 다른지 확인
        var analysis = repository.findAll().getFirst();
        assertThat(analysis.getDeleteTokenHash()).doesNotStartWith("dt_");
        assertThat(analysis.getDeleteTokenHash()).hasSize(64); // SHA-256 hex
    }

    @Test
    void upload_missingShell_returns400() throws Exception {
        String requestBody = """
                {
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "ls", "timestamp": null}]
                }
                """;

        mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("요청 검증 실패"))
                .andExpect(jsonPath("$.fields.shell").exists());
    }

    @Test
    void upload_invalidShell_returns400() throws Exception {
        String requestBody = """
                {
                    "shell": "fish",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "ls", "timestamp": null}]
                }
                """;

        mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.shell").exists());
    }

    @Test
    void upload_unsupportedNormalizerVersion_returns400() throws Exception {
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 99,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "ls", "timestamp": null}]
                }
                """;

        mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.normalizerVersion").exists());
    }

    @Test
    void upload_emptyCommands_returns400() throws Exception {
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": []
                }
                """;

        mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.commands").exists());
    }

    @Test
    void upload_insufficientData_returns422() throws Exception {
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 50,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "ls", "timestamp": null}]
                }
                """;

        mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error").value("insufficient_data"))
                .andExpect(jsonPath("$.totalLines").value(50));
    }

    @Test
    void upload_invalidTimezone_returns400() throws Exception {
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Invalid/Timezone",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "ls", "timestamp": null}]
                }
                """;

        mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.timezone").exists());
    }

    @Test
    void upload_invalidJson_returns400WithoutRequestContent() throws Exception {
        String invalidJson = "{ invalid json }";

        var result = mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("잘못된 JSON 형식입니다"))
                .andReturn();

        // 응답에 요청 내용이 포함되지 않아야 함
        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody).doesNotContain("invalid json");
    }

    @Test
    void upload_contentLengthExceeds10MB_returns413() throws Exception {
        // 10MB 초과 요청
        StringBuilder largeContent = new StringBuilder("{\"shell\":\"zsh\",\"timezone\":\"UTC\",\"normalizerVersion\":1,");
        largeContent.append("\"summary\":{\"totalLines\":1,\"skippedLines\":0,\"timedLines\":0,\"maskedItems\":0,\"maskedByRule\":{}},");
        largeContent.append("\"commands\":[{\"normalized\":\"");

        // 11MB 분량의 데이터
        int targetSize = 11 * 1024 * 1024;
        while (largeContent.length() < targetSize) {
            largeContent.append("x");
        }
        largeContent.append("\",\"timestamp\":null}]}");

        mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(largeContent.toString()))
                .andExpect(status().isPayloadTooLarge());
    }

    // === 상태 조회 테스트 ===

    @Test
    void getStatus_pendingAnalysis_returnsPending() throws Exception {
        // given
        Analysis analysis = createPendingAnalysis("pending123456789012");
        repository.saveAndFlush(analysis);

        // when & then
        mockMvc.perform(get("/api/status/pending123456789012"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("pending123456789012"))
                .andExpect(jsonPath("$.status").value("pending"))
                .andExpect(jsonPath("$.url").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    void getStatus_completedAnalysis_returnsCompletedWithUrl() throws Exception {
        // given
        Analysis analysis = createPendingAnalysis("complete1234567890");
        analysis.complete(new ResultData(Map.of()));
        repository.saveAndFlush(analysis);

        // when & then
        mockMvc.perform(get("/api/status/complete1234567890"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("complete1234567890"))
                .andExpect(jsonPath("$.status").value("completed"))
                .andExpect(jsonPath("$.url").value("http://localhost:8080/r/complete1234567890"))
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    void getStatus_failedAnalysis_returnsFailedWithError() throws Exception {
        // given
        Analysis analysis = createPendingAnalysis("failed123456789012");
        // 3번 실패시켜서 FAILED로 만듦
        analysis.startProcessing();
        analysis.fail("첫 번째 실패");
        analysis.startProcessing();
        analysis.fail("두 번째 실패");
        analysis.startProcessing();
        analysis.fail("분석 중 오류가 발생했습니다");
        repository.saveAndFlush(analysis);

        // when & then
        mockMvc.perform(get("/api/status/failed123456789012"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("failed123456789012"))
                .andExpect(jsonPath("$.status").value("failed"))
                .andExpect(jsonPath("$.error").value("분석 중 오류가 발생했습니다"))
                .andExpect(jsonPath("$.url").doesNotExist());
    }

    @Test
    void getStatus_notFoundId_returns404() throws Exception {
        mockMvc.perform(get("/api/status/notexist1234567890"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("분석 결과를 찾을 수 없습니다"));
    }

    @Test
    void getStatus_processingAnalysis_returnsPending() throws Exception {
        // given - PROCESSING 상태는 API에서 pending으로 보여야 함
        Analysis analysis = createPendingAnalysis("process12345678901");
        analysis.startProcessing();
        repository.saveAndFlush(analysis);

        // when & then
        mockMvc.perform(get("/api/status/process12345678901"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("pending"));
    }

    // === 삭제 API 테스트 ===

    @Test
    void delete_withCorrectToken_returns204AndDataGone() throws Exception {
        // given
        String token = "dt_testtoken12345678901234567890123456";
        String hash = tokenGenerator.hash(token);
        Analysis analysis = Analysis.create("delete123456789012", hash, "zsh", "Asia/Seoul", 1,
                new UploadData(null, List.of(), List.of(), null));
        repository.saveAndFlush(analysis);

        // when
        mockMvc.perform(delete("/api/result/delete123456789012")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // then - 상태 조회 시 404
        mockMvc.perform(get("/api/status/delete123456789012"))
                .andExpect(status().isNotFound());

        // DB에서도 삭제됨
        assertThat(repository.findById("delete123456789012")).isEmpty();
    }

    @Test
    void delete_withWrongToken_returns403AndDataRemains() throws Exception {
        // given
        String correctToken = "dt_correcttoken1234567890123456789012";
        String wrongToken = "dt_wrongtoken12345678901234567890123";
        String hash = tokenGenerator.hash(correctToken);
        Analysis analysis = Analysis.create("delete403test12345", hash, "zsh", "Asia/Seoul", 1,
                new UploadData(null, List.of(), List.of(), null));
        repository.saveAndFlush(analysis);

        // when
        mockMvc.perform(delete("/api/result/delete403test12345")
                        .header("Authorization", "Bearer " + wrongToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("삭제 권한이 없습니다"));

        // then - 데이터는 남아 있음
        assertThat(repository.findById("delete403test12345")).isPresent();
    }

    @Test
    void delete_withoutToken_returns403AndDataRemains() throws Exception {
        // given
        String token = "dt_testtoken12345678901234567890123456";
        String hash = tokenGenerator.hash(token);
        Analysis analysis = Analysis.create("deletenotoken1234", hash, "zsh", "Asia/Seoul", 1,
                new UploadData(null, List.of(), List.of(), null));
        repository.saveAndFlush(analysis);

        // when - Authorization 헤더 없이 요청
        mockMvc.perform(delete("/api/result/deletenotoken1234"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("삭제 권한이 없습니다"));

        // then - 데이터는 남아 있음
        assertThat(repository.findById("deletenotoken1234")).isPresent();
    }

    @Test
    void delete_notFoundId_returns404() throws Exception {
        mockMvc.perform(delete("/api/result/notexist1234567890")
                        .header("Authorization", "Bearer dt_anytoken"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("분석 결과를 찾을 수 없습니다"));
    }

    // === 결과 조회 API 테스트 ===

    @Test
    void getResult_pendingAnalysis_returnsPendingStatus() throws Exception {
        // given
        Analysis analysis = createPendingAnalysis("resultpending12345");
        repository.saveAndFlush(analysis);

        // when & then
        mockMvc.perform(get("/api/result/resultpending12345"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("resultpending12345"))
                .andExpect(jsonPath("$.status").value("pending"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.cards").doesNotExist())
                .andExpect(jsonPath("$.expiresAt").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    void getResult_failedAnalysis_returnsFailedWithError() throws Exception {
        // given
        Analysis analysis = createPendingAnalysis("resultfailed12345");
        analysis.startProcessing();
        analysis.fail("첫 번째");
        analysis.startProcessing();
        analysis.fail("두 번째");
        analysis.startProcessing();
        analysis.fail("분석 중 오류가 발생했어요");
        repository.saveAndFlush(analysis);

        // when & then
        mockMvc.perform(get("/api/result/resultfailed12345"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("resultfailed12345"))
                .andExpect(jsonPath("$.status").value("failed"))
                .andExpect(jsonPath("$.error").value("분석 중 오류가 발생했어요"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.cards").doesNotExist());
    }

    @Test
    void getResult_completedAnalysis_returnsAllCardFields() throws Exception {
        // given
        Analysis analysis = createPendingAnalysis("resultcomplete1234");
        Map<String, Object> cards = new java.util.HashMap<>();
        cards.put("intro", Map.of("totalLines", 100, "distinctCommands", 10));
        cards.put("top5", List.of(Map.of("name", "git", "count", 50, "ratio", 50)));
        cards.put("busiest", null);
        cards.put("typo", null);
        cards.put("sequence", null);
        cards.put("alias", Map.of("command", "docker compose up", "count", 20, "length", 18, "suggestedAlias", "dcu"));
        cards.put("type", null);
        analysis.complete(new ResultData(cards));
        repository.saveAndFlush(analysis);

        // when & then
        mockMvc.perform(get("/api/result/resultcomplete1234"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("resultcomplete1234"))
                .andExpect(jsonPath("$.status").value("completed"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.shell").value("zsh"))
                .andExpect(jsonPath("$.timezone").value("Asia/Seoul"))
                .andExpect(jsonPath("$.cards.intro.totalLines").value(100))
                .andExpect(jsonPath("$.cards.top5[0].name").value("git"))
                .andExpect(jsonPath("$.cards.alias.suggestedAlias").value("dcu"));
    }

    @Test
    void getResult_notFoundId_returns404() throws Exception {
        mockMvc.perform(get("/api/result/notexistresult123"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("분석 결과를 찾을 수 없습니다"));
    }

    @Test
    void getResult_completedAnalysis_doesNotContainTokenOrUploadData() throws Exception {
        // given
        Analysis analysis = createPendingAnalysis("resultnoleak12345");
        analysis.complete(new ResultData(Map.of("intro", Map.of("totalLines", 100))));
        repository.saveAndFlush(analysis);

        // when
        var result = mockMvc.perform(get("/api/result/resultnoleak12345"))
                .andExpect(status().isOk())
                .andReturn();

        // then - 응답에 토큰이나 uploadData가 없어야 함
        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody).doesNotContain("deleteToken");
        assertThat(responseBody).doesNotContain("deleteTokenHash");
        assertThat(responseBody).doesNotContain("uploadData");
        assertThat(responseBody).doesNotContain("upload_data");
        assertThat(responseBody).doesNotContain("hash123");
    }

    // === alias 검증 테스트 ===

    @Test
    void upload_invalidAlias_uploadSucceedsButAliasIsNull() throws Exception {
        // given - suggestedAlias가 11자 (10자 초과)
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "git status", "timestamp": null}],
                    "alias": {
                        "command": "docker compose up",
                        "count": 50,
                        "length": 20,
                        "suggestedAlias": "verylongalias"
                    }
                }
                """;

        // when - 업로드
        var uploadResult = mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn();

        String id = uploadResult.getResponse().getContentAsString()
                .split("\"id\":\"")[1].split("\"")[0];

        // 대기열 처리
        queueService.processQueue();

        // then - 결과에서 alias는 null
        mockMvc.perform(get("/api/result/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"))
                .andExpect(jsonPath("$.cards.alias").isEmpty());
    }

    @Test
    void upload_invalidAliasWithUppercase_uploadSucceedsButAliasIsNull() throws Exception {
        // given - suggestedAlias에 대문자 포함
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "git status", "timestamp": null}],
                    "alias": {
                        "command": "docker compose up",
                        "count": 50,
                        "length": 20,
                        "suggestedAlias": "DCU"
                    }
                }
                """;

        var uploadResult = mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn();

        String id = uploadResult.getResponse().getContentAsString()
                .split("\"id\":\"")[1].split("\"")[0];

        queueService.processQueue();

        mockMvc.perform(get("/api/result/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards.alias").isEmpty());
    }

    @Test
    void upload_validAlias_aliasInResult() throws Exception {
        // given - 유효한 alias
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "git status", "timestamp": null}],
                    "alias": {
                        "command": "docker compose up",
                        "count": 50,
                        "length": 20,
                        "suggestedAlias": "dcu"
                    }
                }
                """;

        var uploadResult = mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn();

        String id = uploadResult.getResponse().getContentAsString()
                .split("\"id\":\"")[1].split("\"")[0];

        queueService.processQueue();

        mockMvc.perform(get("/api/result/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards.alias.command").value("docker compose up"))
                .andExpect(jsonPath("$.cards.alias.count").value(50))
                .andExpect(jsonPath("$.cards.alias.suggestedAlias").value("dcu"));
    }

    // === CORS 테스트 ===

    @Test
    void getResult_withAllowedOrigin_returnsCorsHeaders() throws Exception {
        Analysis analysis = createPendingAnalysis("corstest123456789");
        analysis.complete(new ResultData(Map.of("intro", Map.of("totalLines", 100))));
        repository.saveAndFlush(analysis);

        mockMvc.perform(get("/api/result/corstest123456789")
                        .header("Origin", "http://localhost:3000"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }

    @Test
    void getResult_withNotAllowedOrigin_noCorsHeaders() throws Exception {
        Analysis analysis = createPendingAnalysis("corstest2345678901");
        analysis.complete(new ResultData(Map.of("intro", Map.of("totalLines", 100))));
        repository.saveAndFlush(analysis);

        // 허용되지 않은 출처에서는 CORS 헤더가 없거나 요청이 차단됨
        var result = mockMvc.perform(get("/api/result/corstest2345678901")
                        .header("Origin", "http://evil.com"))
                .andReturn();

        // CORS 헤더가 없거나, 출처가 일치하지 않아야 함
        String corsHeader = result.getResponse().getHeader("Access-Control-Allow-Origin");
        assertThat(corsHeader).satisfiesAnyOf(
                header -> assertThat(header).isNull(),
                header -> assertThat(header).isNotEqualTo("http://evil.com")
        );
    }

    @Test
    void getStatus_withAllowedOrigin_returnsCorsHeaders() throws Exception {
        Analysis analysis = createPendingAnalysis("corsstatustest123");
        repository.saveAndFlush(analysis);

        mockMvc.perform(get("/api/status/corsstatustest123")
                        .header("Origin", "http://localhost:3000"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }

    // === 업로드 → 대기열 처리 → 완료 통합 테스트 ===

    @Test
    void uploadAndProcess_fullFlow_becomesCompleted() throws Exception {
        // given - 업로드
        String requestBody = """
                {
                    "shell": "zsh",
                    "timezone": "Asia/Seoul",
                    "normalizerVersion": 1,
                    "summary": {
                        "totalLines": 100,
                        "skippedLines": 0,
                        "timedLines": 0,
                        "maskedItems": 0,
                        "maskedByRule": {}
                    },
                    "commands": [{"normalized": "git status", "timestamp": null}]
                }
                """;

        var uploadResult = mockMvc.perform(post("/api/upload")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andReturn();

        // ID 추출
        String responseBody = uploadResult.getResponse().getContentAsString();
        String id = responseBody.split("\"id\":\"")[1].split("\"")[0];

        // when - 대기열 처리
        queueService.processQueue();

        // then - 상태 조회 시 completed
        mockMvc.perform(get("/api/status/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"))
                .andExpect(jsonPath("$.url", containsString(id)));
    }

    private Analysis createPendingAnalysis(String id) {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", 1735000000L),
                new CommandEntry("git commit -m <ARG>", 1735000060L),
                new CommandEntry("npm install", 1735000120L)
        );
        UploadSummary summary = new UploadSummary(100, 0, 3, 0, Map.of());
        UploadData uploadData = new UploadData(summary, commands, List.of(), null);
        return Analysis.create(id, "hash123", "zsh", "Asia/Seoul", 1, uploadData);
    }
}
