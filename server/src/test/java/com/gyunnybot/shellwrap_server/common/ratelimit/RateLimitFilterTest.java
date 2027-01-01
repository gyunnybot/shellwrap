package com.gyunnybot.shellwrap_server.common.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * IP별 요청 제한 테스트.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "shellwrap.ratelimit.requests-per-minute=5"  // 테스트용 낮은 제한
})
class RateLimitFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter.clear();
    }

    @Test
    void sameIp_exceedsLimit_returns429() throws Exception {
        // given - 5회 요청 성공 (제한이 5로 설정됨)
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/status/test123")
                            .with(request -> {
                                request.setRemoteAddr("192.168.1.100");
                                return request;
                            }))
                    .andExpect(status().isNotFound());  // 404지만 rate limit은 통과
        }

        // when - 6번째 요청
        mockMvc.perform(get("/api/status/test456")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.100");
                            return request;
                        }))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").value("요청이 너무 많습니다. 잠시 후 다시 시도해주세요."));
    }

    @Test
    void differentIp_notAffectedByOtherIpLimit() throws Exception {
        // given - IP A가 제한에 도달
        for (int i = 0; i < 5; i++) {
            rateLimiter.tryConsume("192.168.1.100");
        }

        // when - IP B로 요청
        mockMvc.perform(get("/api/status/test123")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.200");
                            return request;
                        }))
                .andExpect(status().isNotFound());  // 404 (rate limit 통과, ID 없음)

        // then - IP A는 여전히 제한됨
        mockMvc.perform(get("/api/status/test123")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.100");
                            return request;
                        }))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void nonApiPath_notRateLimited() throws Exception {
        // given - 제한 초과 상태
        for (int i = 0; i < 10; i++) {
            rateLimiter.tryConsume("192.168.1.100");
        }

        // when - /api가 아닌 경로 요청 (actuator 등)
        // 이 테스트는 필터가 /api 경로만 체크하는지 확인
        // 실제로 /health 같은 경로가 있어야 하지만, 없으면 404가 나옴
        // 여기서는 RateLimitFilter의 shouldNotFilter 로직만 확인
        mockMvc.perform(get("/actuator/health")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.100");
                            return request;
                        }))
                .andExpect(status().isOk());  // actuator는 rate limit 적용 안 됨
    }
}
