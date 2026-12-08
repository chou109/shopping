package com.neuedu.system.demoai.repository;

import com.neuedu.system.demoai.entity.AIChatMetricEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface AIChatMetricEventRepository extends JpaRepository<AIChatMetricEvent, Long> {
    @Query("SELECT COUNT(event), COALESCE(SUM(event.retrievalHit), 0), COALESCE(SUM(event.toolCalls), 0), " +
            "COALESCE(SUM(event.toolFailures), 0), COALESCE(SUM(event.durationMs), 0), " +
            "COALESCE(SUM(event.promptTokens), 0), COALESCE(SUM(event.completionTokens), 0), " +
            "COALESCE(SUM(event.estimatedCost), 0), COALESCE(SUM(event.handoff), 0), " +
            "COUNT(event.knowledgeCited), COALESCE(SUM(event.knowledgeCited), 0) " +
            "FROM AIChatMetricEvent event WHERE event.createTime >= :since")
    Object[] summarizeSince(@Param("since") LocalDateTime since);

    @Query(value = "SELECT MAX(CASE WHEN sample_rank = CEIL(sample_count * 0.50) THEN duration_ms END), "
            + "MAX(CASE WHEN sample_rank = CEIL(sample_count * 0.95) THEN duration_ms END) "
            + "FROM (SELECT duration_ms, ROW_NUMBER() OVER (ORDER BY duration_ms) AS sample_rank, "
            + "COUNT(*) OVER () AS sample_count FROM ai_chat_metric_event WHERE create_time >= :since) AS samples",
            nativeQuery = true)
    Object[] latencyPercentilesSince(@Param("since") LocalDateTime since);

    long deleteByCreateTimeBefore(LocalDateTime cutoff);
}
