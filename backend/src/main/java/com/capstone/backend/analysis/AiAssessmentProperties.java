package com.capstone.backend.analysis;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Settings under {@code ai.assessment.*}. The API key is never here: the SDK reads ANTHROPIC_API_KEY. */
@Component
@ConfigurationProperties(prefix = "ai.assessment")
public class AiAssessmentProperties {

    /** Off by default: every assessment is a paid API call. */
    private boolean enabled = false;
    private String model = "claude-opus-5-5";
    private long maxTokens = 16000;
    /** Telemetry is noisy (Sysmon logs everything); only this many events go into one prompt. */
    private int maxEventsInPrompt = 150;
    /** Attacker-controlled strings are truncated to this length before they reach the model. */
    private int maxFieldLength = 300;
    /** Cost guard: telemetry ingest is unauthenticated, so cap how many assessments one run can trigger. */
    private int maxAssessmentsPerRun = 3;
    private long timeoutSeconds = 180;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public long getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(long maxTokens) {
        this.maxTokens = maxTokens;
    }

    public int getMaxEventsInPrompt() {
        return maxEventsInPrompt;
    }

    public void setMaxEventsInPrompt(int maxEventsInPrompt) {
        this.maxEventsInPrompt = maxEventsInPrompt;
    }

    public int getMaxFieldLength() {
        return maxFieldLength;
    }

    public void setMaxFieldLength(int maxFieldLength) {
        this.maxFieldLength = maxFieldLength;
    }

    public int getMaxAssessmentsPerRun() {
        return maxAssessmentsPerRun;
    }

    public void setMaxAssessmentsPerRun(int maxAssessmentsPerRun) {
        this.maxAssessmentsPerRun = maxAssessmentsPerRun;
    }

    public long getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(long timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }
}
