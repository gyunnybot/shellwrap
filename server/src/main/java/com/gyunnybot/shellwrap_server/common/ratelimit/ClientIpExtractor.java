package com.gyunnybot.shellwrap_server.common.ratelimit;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 클라이언트 IP 주소를 추출한다.
 *
 * <p>현재는 getRemoteAddr()만 사용한다.
 * 9일 차에 Nginx 등 리버스 프록시 뒤에 배포할 때,
 * X-Forwarded-For 헤더 처리를 이 클래스에서만 수정하면 된다.</p>
 *
 * <p>TODO: 배포 시 X-Forwarded-For 처리 추가
 * - 신뢰할 수 있는 프록시 IP 목록 설정
 * - X-Forwarded-For 체인에서 첫 번째 외부 IP 추출
 * - IP 스푸핑 방지</p>
 *
 * @see <a href="https://developer.mozilla.org/en-US/docs/Web/HTTP/Headers/X-Forwarded-For">X-Forwarded-For</a>
 */
public final class ClientIpExtractor {

    private ClientIpExtractor() {
        // 유틸리티 클래스
    }

    /**
     * 요청에서 클라이언트 IP를 추출한다.
     *
     * @param request HTTP 요청
     * @return 클라이언트 IP 주소
     */
    public static String extract(HttpServletRequest request) {
        // 현재는 직접 연결된 클라이언트 IP만 사용
        // 프록시 뒤 배포 시 X-Forwarded-For 처리 필요
        return request.getRemoteAddr();
    }
}
