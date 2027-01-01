package com.gyunnybot.shellwrap_server.analysis.controller;

import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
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
                        "totalLines": 50,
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
}
