package com.gyunnybot.shellwrap_server.analysis.repository;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.AnalysisStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface AnalysisRepository extends JpaRepository<Analysis, String> {

    /**
     * 만료된 분석 결과를 삭제한다.
     */
    @Modifying
    @Query("DELETE FROM Analysis a WHERE a.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);

    /**
     * 오래된 PROCESSING 상태 목록을 조회한다 (서버 재시작 시 복구용).
     */
    @Query("SELECT a FROM Analysis a WHERE a.status = :status AND a.startedAt < :threshold")
    List<Analysis> findStaleProcessing(
            @Param("status") AnalysisStatus status,
            @Param("threshold") Instant threshold
    );

    /**
     * PENDING 상태인 분석 작업을 생성 순서대로 조회한다.
     */
    List<Analysis> findByStatusOrderByCreatedAtAsc(AnalysisStatus status);

    /**
     * PENDING 상태를 PROCESSING으로 변경한다 (조건부 업데이트).
     * 동시 처리 방지를 위해 WHERE 조건에 status 확인 포함.
     *
     * @return 업데이트된 행 수 (0이면 이미 다른 처리기가 가져감)
     */
    @Modifying
    @Query("UPDATE Analysis a SET a.status = 'PROCESSING', a.startedAt = :now, a.attempts = a.attempts + 1 " +
            "WHERE a.id = :id AND a.status = 'PENDING'")
    int claimForProcessing(@Param("id") String id, @Param("now") Instant now);
}
