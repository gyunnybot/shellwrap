package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.AnalysisStatus;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.dto.ResultResponse;
import com.gyunnybot.shellwrap_server.analysis.dto.StatusResponse;
import com.gyunnybot.shellwrap_server.analysis.dto.UploadRequest;
import com.gyunnybot.shellwrap_server.analysis.dto.UploadResponse;
import com.gyunnybot.shellwrap_server.analysis.exception.AnalysisNotFoundException;
import com.gyunnybot.shellwrap_server.analysis.exception.InvalidDeleteTokenException;
import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import com.gyunnybot.shellwrap_server.analysis.support.AnalysisIdGenerator;
import com.gyunnybot.shellwrap_server.analysis.support.DeleteTokenGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class AnalysisService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);

    private final AnalysisRepository repository;
    private final AnalysisIdGenerator idGenerator;
    private final DeleteTokenGenerator tokenGenerator;
    private final String publicBaseUrl;

    public AnalysisService(
            AnalysisRepository repository,
            AnalysisIdGenerator idGenerator,
            DeleteTokenGenerator tokenGenerator,
            @Value("${shellwrap.public-base-url:http://localhost:8080}") String publicBaseUrl
    ) {
        this.repository = repository;
        this.idGenerator = idGenerator;
        this.tokenGenerator = tokenGenerator;
        this.publicBaseUrl = publicBaseUrl;
    }

    @Transactional
    public UploadResponse upload(UploadRequest request) {
        String id = generateUniqueId();
        String deleteToken = tokenGenerator.generate();
        String deleteTokenHash = tokenGenerator.hash(deleteToken);

        UploadData uploadData = new UploadData(
                request.summary(),
                request.commands(),
                request.notInstalledCommands(),
                request.alias()
        );

        Analysis analysis = Analysis.create(
                id,
                deleteTokenHash,
                request.shell(),
                request.timezone(),
                request.normalizerVersion(),
                uploadData
        );

        repository.save(analysis);

        return new UploadResponse(
                id,
                publicBaseUrl + "/r/" + id,
                "pending",
                deleteToken
        );
    }

    private String generateUniqueId() {
        // ID 충돌 가능성은 극히 낮지만 (36^20), 확인하고 재생성
        for (int i = 0; i < 10; i++) {
            String id = idGenerator.generate();
            if (!repository.existsById(id)) {
                return id;
            }
        }
        throw new IllegalStateException("Failed to generate unique ID after 10 attempts");
    }

    @Transactional(readOnly = true)
    public StatusResponse getStatus(String id) {
        Analysis analysis = repository.findById(id)
                .orElseThrow(() -> new AnalysisNotFoundException(id));

        // 만료된 결과는 404
        if (analysis.getExpiresAt().isBefore(Instant.now())) {
            throw new AnalysisNotFoundException(id);
        }

        String apiStatus = analysis.getApiStatus();

        return switch (analysis.getStatus()) {
            case COMPLETED -> StatusResponse.completed(id, publicBaseUrl + "/r/" + id);
            case FAILED -> StatusResponse.failed(id, analysis.getErrorMessage());
            default -> StatusResponse.pending(id);  // PENDING, PROCESSING
        };
    }

    /**
     * 분석 결과를 조회한다.
     * 웹 프론트엔드에서 호출하며, 상태에 따라 다른 응답을 반환한다.
     *
     * <ul>
     *   <li>pending/processing: id, status, createdAt</li>
     *   <li>failed: id, status, error, createdAt</li>
     *   <li>completed: id, status, createdAt, expiresAt, shell, timezone, cards</li>
     * </ul>
     *
     * @param id 분석 ID
     * @return 분석 결과
     * @throws AnalysisNotFoundException ID가 없거나 만료됨
     */
    @Transactional(readOnly = true)
    public ResultResponse getResult(String id) {
        Analysis analysis = repository.findById(id)
                .orElseThrow(() -> new AnalysisNotFoundException(id));

        // 만료된 결과는 404
        if (analysis.getExpiresAt().isBefore(Instant.now())) {
            throw new AnalysisNotFoundException(id);
        }

        // 상태에 따라 적절한 응답 반환 (pending, failed, completed)
        return ResultResponse.from(analysis);
    }

    /**
     * 분석 결과를 삭제한다.
     *
     * @param id    분석 ID
     * @param token 삭제 토큰 (Authorization: Bearer 값)
     * @throws AnalysisNotFoundException   ID가 없을 때
     * @throws InvalidDeleteTokenException 토큰이 없거나 틀렸을 때
     */
    @Transactional
    public void delete(String id, String token) {
        Analysis analysis = repository.findById(id)
                .orElseThrow(() -> new AnalysisNotFoundException(id));

        // 토큰이 없거나 틀리면 403 (토큰 값은 로그에 남기지 않음)
        if (token == null || !tokenGenerator.verify(token, analysis.getDeleteTokenHash())) {
            log.warn("분석 삭제 실패: ID={}, 토큰 불일치", id);
            throw new InvalidDeleteTokenException();
        }

        repository.delete(analysis);
        log.info("분석 삭제 완료: ID={}", id);
    }
}
