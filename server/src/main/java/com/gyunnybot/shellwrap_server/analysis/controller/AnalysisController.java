package com.gyunnybot.shellwrap_server.analysis.controller;

import com.gyunnybot.shellwrap_server.analysis.dto.StatusResponse;
import com.gyunnybot.shellwrap_server.analysis.dto.UploadRequest;
import com.gyunnybot.shellwrap_server.analysis.dto.UploadResponse;
import com.gyunnybot.shellwrap_server.analysis.exception.UnsupportedNormalizerVersionException;
import com.gyunnybot.shellwrap_server.analysis.service.AnalysisService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
        if (!request.isSupportedNormalizerVersion()) {
            throw new UnsupportedNormalizerVersionException(request.normalizerVersion());
        }

        UploadResponse response = analysisService.upload(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping("/status/{id}")
    public ResponseEntity<StatusResponse> getStatus(@PathVariable String id) {
        StatusResponse response = analysisService.getStatus(id);
        return ResponseEntity.ok(response);
    }
}
