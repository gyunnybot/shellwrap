package com.gyunnybot.shellwrap_server.analysis.controller;

import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import com.gyunnybot.shellwrap_server.analysis.service.AnalysisQueueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * retain-upload-data=false 설정에서 alias가 result에 남는지 테스트.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "shellwrap.retain-upload-data=false")
class ResultApiRetainUploadDataFalseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnalysisRepository repository;

    @Autowired
    private AnalysisQueueService queueService;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void alias_remainsInResult_whenUploadDataCleared() throws Exception {
        // given - 유효한 alias 포함 업로드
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
                        "command": "docker compose up -d",
                        "count": 100,
                        "length": 22,
                        "suggestedAlias": "dcud"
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

        // when - 대기열 처리 (retain-upload-data=false이므로 upload_data 삭제됨)
        queueService.processQueue();

        // then - upload_data는 없지만 alias는 result에 있음
        var analysis = repository.findById(id).orElseThrow();
        assertThat(analysis.getUploadData()).isNull();  // upload_data 삭제됨

        mockMvc.perform(get("/api/result/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("completed"))
                .andExpect(jsonPath("$.cards.alias.command").value("docker compose up -d"))
                .andExpect(jsonPath("$.cards.alias.suggestedAlias").value("dcud"));
    }
}
