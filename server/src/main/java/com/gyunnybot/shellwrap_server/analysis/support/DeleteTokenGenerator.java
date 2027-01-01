package com.gyunnybot.shellwrap_server.analysis.support;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 삭제 토큰 생성 및 해시 처리.
 * 토큰 형식: dt_ + 32바이트 base64url 인코딩
 * DB 저장: SHA-256 해시 (16진수)
 */
@Component
public class DeleteTokenGenerator {

    private static final String TOKEN_PREFIX = "dt_";
    private static final int TOKEN_BYTES = 32;

    private final SecureRandom random;

    public DeleteTokenGenerator() {
        this.random = new SecureRandom();
    }

    // 테스트에서 SecureRandom을 주입할 수 있도록
    DeleteTokenGenerator(SecureRandom random) {
        this.random = random;
    }

    /**
     * 새 삭제 토큰을 생성한다.
     *
     * @return dt_ 접두사가 붙은 토큰 (예: dt_abc123...)
     */
    public String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return TOKEN_PREFIX + encoded;
    }

    /**
     * 토큰의 SHA-256 해시를 16진수 문자열로 반환한다.
     *
     * @param token 원본 토큰
     * @return 64자 16진수 해시
     */
    public String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256은 모든 JVM에서 지원
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /**
     * 제공된 토큰이 저장된 해시와 일치하는지 확인한다.
     * 타이밍 공격 방지를 위해 MessageDigest.isEqual 사용.
     *
     * @param token      확인할 토큰
     * @param storedHash DB에 저장된 해시
     * @return 일치 여부
     */
    public boolean verify(String token, String storedHash) {
        String tokenHash = hash(token);
        return MessageDigest.isEqual(
                tokenHash.getBytes(StandardCharsets.UTF_8),
                storedHash.getBytes(StandardCharsets.UTF_8)
        );
    }
}
