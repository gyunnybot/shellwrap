package com.gyunnybot.shellwrap_server.common.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;

/**
 * Jackson 설정.
 * JSON 파싱 오류 메시지에 요청 내용이 포함되지 않도록 한다.
 */
@Configuration
public class JacksonConfig {

    @Bean
    public JsonMapperBuilderCustomizer jsonMapperCustomizer() {
        return builder -> builder
                // 파싱 오류 메시지에 소스 내용을 포함하지 않음
                .disable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION)
                // 알 수 없는 필드는 무시
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }
}
