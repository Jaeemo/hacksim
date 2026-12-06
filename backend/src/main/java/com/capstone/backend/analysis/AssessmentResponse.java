package com.capstone.backend.analysis;

import java.time.Instant;

/** Latest assessment state for a run. {@code assessment} is null unless {@code status} is COMPLETED. */
public record AssessmentResponse(
        Long runId,
        String status,
        int eventCount,
        String model,
        String overallSeverity,
        SecurityAssessment assessment,
        String failureReason,
        Instant createdAt,
        Instant completedAt) {

    static AssessmentResponse from(Long runId, RunAssessment entity, SecurityAssessment parsed) {
        return new AssessmentResponse(
                runId,
                entity.getStatus().name(),
                entity.getEventCount(),
                entity.getModel(),
                entity.getOverallSeverity(),
                parsed,
                entity.getFailureReason(),
                entity.getCreatedAt(),
                entity.getCompletedAt());
    }
}
