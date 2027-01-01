package com.gyunnybot.shellwrap_server.analysis.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/**
 * 분석 작업 엔티티.
 */
@Entity
@Table(name = "analysis", indexes = {
        @Index(name = "idx_status", columnList = "status"),
        @Index(name = "idx_expires_at", columnList = "expires_at")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Analysis {

    private static final int EXPIRATION_DAYS = 7;

    @Id
    @Column(length = 20)
    private String id;

    @Column(name = "delete_token_hash", nullable = false, length = 64)
    private String deleteTokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AnalysisStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(nullable = false, length = 8)
    private String shell;

    @Column(nullable = false, length = 64)
    private String timezone;

    @Column(name = "normalizer_version", nullable = false)
    private int normalizerVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "upload_data", columnDefinition = "json")
    private UploadData uploadData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result_data", columnDefinition = "json")
    private ResultData resultData;

    @Column(name = "created_at", nullable = false, columnDefinition = "datetime(6)")
    private Instant createdAt;

    @Column(name = "started_at", columnDefinition = "datetime(6)")
    private Instant startedAt;

    @Column(name = "completed_at", columnDefinition = "datetime(6)")
    private Instant completedAt;

    @Column(name = "expires_at", nullable = false, columnDefinition = "datetime(6)")
    private Instant expiresAt;

    /**
     * 새 분석 작업을 생성한다.
     */
    public static Analysis create(
            String id,
            String deleteTokenHash,
            String shell,
            String timezone,
            int normalizerVersion,
            UploadData uploadData
    ) {
        Analysis analysis = new Analysis();
        analysis.id = id;
        analysis.deleteTokenHash = deleteTokenHash;
        analysis.status = AnalysisStatus.PENDING;
        analysis.attempts = 0;
        analysis.shell = shell;
        analysis.timezone = timezone;
        analysis.normalizerVersion = normalizerVersion;
        analysis.uploadData = uploadData;
        analysis.createdAt = Instant.now();
        analysis.expiresAt = analysis.createdAt.plusSeconds(EXPIRATION_DAYS * 24 * 60 * 60);
        return analysis;
    }

    /**
     * 처리 시작 (PENDING -> PROCESSING).
     *
     * @return 상태 변경 성공 여부 (이미 PROCESSING이 아닐 때만 true)
     */
    public boolean startProcessing() {
        if (this.status != AnalysisStatus.PENDING) {
            return false;
        }
        this.status = AnalysisStatus.PROCESSING;
        this.startedAt = Instant.now();
        this.attempts++;
        return true;
    }

    /**
     * 처리 완료 (PROCESSING -> COMPLETED).
     */
    public void complete(ResultData resultData) {
        this.status = AnalysisStatus.COMPLETED;
        this.resultData = resultData;
        this.completedAt = Instant.now();
    }

    /**
     * 처리 실패. 재시도 가능하면 PENDING으로, 3회 초과면 FAILED로.
     */
    public void fail(String errorMessage) {
        if (this.attempts >= 3) {
            this.status = AnalysisStatus.FAILED;
            this.errorMessage = errorMessage;
            this.completedAt = Instant.now();
        } else {
            // 재시도를 위해 PENDING으로 되돌림
            this.status = AnalysisStatus.PENDING;
        }
    }

    /**
     * 오래된 PROCESSING 상태를 PENDING으로 복구 (서버 재시작 시 사용).
     */
    public void resetToRetry() {
        if (this.status == AnalysisStatus.PROCESSING) {
            this.status = AnalysisStatus.PENDING;
            this.startedAt = null;
        }
    }

    /**
     * 분석 완료 후 업로드 데이터 삭제.
     */
    public void clearUploadData() {
        this.uploadData = null;
    }

    /**
     * API 응답용 상태 (PROCESSING은 PENDING으로 보여줌).
     */
    public String getApiStatus() {
        if (this.status == AnalysisStatus.PROCESSING) {
            return "pending";
        }
        return this.status.name().toLowerCase();
    }
}
