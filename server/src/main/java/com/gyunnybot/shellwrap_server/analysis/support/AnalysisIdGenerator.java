package com.gyunnybot.shellwrap_server.analysis.support;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * 분석 ID 생성기.
 * 소문자 영문과 숫자로만 구성된 20자 무작위 ID를 생성한다.
 */
@Component
public class AnalysisIdGenerator {

    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final int ID_LENGTH = 20;

    private final SecureRandom random;

    public AnalysisIdGenerator() {
        this.random = new SecureRandom();
    }

    // 테스트에서 SecureRandom을 주입할 수 있도록
    AnalysisIdGenerator(SecureRandom random) {
        this.random = random;
    }

    public String generate() {
        StringBuilder sb = new StringBuilder(ID_LENGTH);
        for (int i = 0; i < ID_LENGTH; i++) {
            int index = random.nextInt(ALPHABET.length());
            sb.append(ALPHABET.charAt(index));
        }
        return sb.toString();
    }
}
