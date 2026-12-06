package com.capstone.backend.analysis;

import com.capstone.backend.detonation.DetonationRun;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * One AI assessment attempt for a detonation run. Every attempt is kept — including refusals and
 * failures — so the dashboard can show progress and the per-run cost cap counts real API calls.
 */
@Entity
@Table(name = "run_assessment")
public class RunAssessment {

    public enum Status { PENDING, COMPLETED, REFUSED, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private DetonationRun detonationRun;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    /** Number of telemetry events the assessment was based on; a new batch makes it stale. */
    @Column(nullable = false)
    private int eventCount;

    @Column(length = 64)
    private String model;

    @Column(length = 16)
    private String overallSeverity;

    @Column(columnDefinition = "text")
    private String resultJson;

    @Column(length = 500)
    private String failureReason;

    private Long inputTokens;

    private Long outputTokens;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant completedAt;

    protected RunAssessment() {
    }

    public static RunAssessment pending(DetonationRun run, int eventCount, String model) {
        RunAssessment assessment = new RunAssessment();
        assessment.detonationRun = run;
        assessment.eventCount = eventCount;
        assessment.model = model;
        assessment.status = Status.PENDING;
        assessment.createdAt = Instant.now();
        return assessment;
    }

    public void complete(String resultJson, String overallSeverity, long inputTokens, long outputTokens) {
        this.status = Status.COMPLETED;
        this.resultJson = resultJson;
        this.overallSeverity = overallSeverity;
        recordUsage(inputTokens, outputTokens);
    }

    public void refuse(String reason, long inputTokens, long outputTokens) {
        this.status = Status.REFUSED;
        this.failureReason = truncate(reason);
        recordUsage(inputTokens, outputTokens);
    }

    public void fail(String reason) {
        this.status = Status.FAILED;
        this.failureReason = truncate(reason);
        this.completedAt = Instant.now();
    }

    private void recordUsage(long inputTokens, long outputTokens) {
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.completedAt = Instant.now();
    }

    private static String truncate(String value) {
        return value != null && value.length() > 500 ? value.substring(0, 500) : value;
    }

    public Long getId() {
        return id;
    }

    public Status getStatus() {
        return status;
    }

    public int getEventCount() {
        return eventCount;
    }

    public String getModel() {
        return model;
    }

    public String getOverallSeverity() {
        return overallSeverity;
    }

    public String getResultJson() {
        return resultJson;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Long getInputTokens() {
        return inputTokens;
    }

    public Long getOutputTokens() {
        return outputTokens;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
