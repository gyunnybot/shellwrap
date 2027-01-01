package com.gyunnybot.shellwrap_server.common.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * 요청 본문 크기를 10MB로 제한하는 필터.
 * Content-Length 헤더가 없거나 거짓일 수 있으므로 실제 읽기 중에도 확인한다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestSizeLimitFilter extends OncePerRequestFilter {

    private static final long MAX_SIZE = 10 * 1024 * 1024; // 10MB

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        // Content-Length 헤더로 먼저 확인
        long contentLength = request.getContentLengthLong();
        if (contentLength > MAX_SIZE) {
            sendPayloadTooLarge(response);
            return;
        }

        // POST/PUT/PATCH 요청만 본문 크기 확인
        String method = request.getMethod();
        if ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method) || "PATCH".equalsIgnoreCase(method)) {
            SizeLimitedRequestWrapper wrapper = new SizeLimitedRequestWrapper(request, MAX_SIZE);
            try {
                filterChain.doFilter(wrapper, response);
            } catch (RequestTooLargeException e) {
                sendPayloadTooLarge(response);
            }
        } else {
            filterChain.doFilter(request, response);
        }
    }

    private void sendPayloadTooLarge(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"요청 본문이 너무 큽니다 (최대 10MB)\"}");
    }

    /**
     * 읽기 중 크기 제한을 확인하는 래퍼.
     */
    private static class SizeLimitedRequestWrapper extends HttpServletRequestWrapper {

        private final byte[] body;

        public SizeLimitedRequestWrapper(HttpServletRequest request, long maxSize) throws IOException {
            super(request);
            this.body = readWithLimit(request.getInputStream(), maxSize);
        }

        private byte[] readWithLimit(InputStream input, long maxSize) throws IOException {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            long totalRead = 0;
            int bytesRead;

            while ((bytesRead = input.read(buffer)) != -1) {
                totalRead += bytesRead;
                if (totalRead > maxSize) {
                    throw new RequestTooLargeException();
                }
                output.write(buffer, 0, bytesRead);
            }

            return output.toByteArray();
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return byteArrayInputStream.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    // 동기 방식이므로 구현 불필요
                }

                @Override
                public int read() {
                    return byteArrayInputStream.read();
                }
            };
        }
    }

    private static class RequestTooLargeException extends RuntimeException {
    }
}
