package com.gyunnybot.shellwrap_server.analysis.controller;

import com.gyunnybot.shellwrap_server.analysis.dto.ResultResponse;
import com.gyunnybot.shellwrap_server.analysis.dto.StatusResponse;
import com.gyunnybot.shellwrap_server.analysis.dto.UploadRequest;
import com.gyunnybot.shellwrap_server.analysis.dto.UploadResponse;
import com.gyunnybot.shellwrap_server.analysis.exception.InsufficientDataException;
import com.gyunnybot.shellwrap_server.analysis.exception.InvalidTimezoneException;
import com.gyunnybot.shellwrap_server.analysis.exception.UnsupportedNormalizerVersionException;
import com.gyunnybot.shellwrap_server.analysis.service.AnalysisService;
import jakarta.validation.Valid;

import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AnalysisController {

    private final AnalysisService analysisService;

    public AnalysisController(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping("/upload")
    public ResponseEntity<UploadResponse> upload(@Valid @RequestBody UploadRequest request) {
        // normalizerVersion 검증
        if (!request.isSupportedNormalizerVersion()) {
            throw new UnsupportedNormalizerVersionException(request.normalizerVersion());
        }

        // timezone 검증 (ZoneId.of()로 확인)
        try {
            ZoneId.of(request.timezone());
        } catch (Exception e) {
            throw new InvalidTimezoneException(request.timezone());
        }

        // 최소 줄 수 검증 (100줄 이상)
        if (request.summary().totalLines() < 100) {
            throw new InsufficientDataException(request.summary().totalLines());
        }

        UploadResponse response = analysisService.upload(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping("/status/{id}")
    public ResponseEntity<StatusResponse> getStatus(@PathVariable String id) {
        StatusResponse response = analysisService.getStatus(id);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/result/{id}")
    public ResponseEntity<ResultResponse> getResult(@PathVariable String id) {
        ResultResponse response = analysisService.getResult(id);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/result/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        // Authorization: Bearer <token> 형식에서 토큰 추출
        String token = extractBearerToken(authorization);
        analysisService.delete(id, token);
        return ResponseEntity.noContent().build();
    }

    private String extractBearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        return authorization.substring(7);
    }
}
