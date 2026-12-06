package com.capstone.backend.analysis;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Creates the Claude client only when {@code ai.assessment.enabled=true}. When it is off, no
 * {@link AssessmentClient} bean exists and the assessment service quietly does nothing, so the app
 * runs (and tests pass) without an API key.
 */
@Configuration
@ConditionalOnProperty(prefix = "ai.assessment", name = "enabled", havingValue = "true")
public class AiAssessmentConfig {

    @Bean(destroyMethod = "close")
    public AnthropicClient anthropicClient(AiAssessmentProperties properties) {
        // fromEnv() reads ANTHROPIC_API_KEY from the backend's environment; the key never reaches React.
        return AnthropicOkHttpClient.builder()
                .fromEnv()
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .maxRetries(2)
                .build();
    }

    @Bean
    public AssessmentClient assessmentClient(AnthropicClient anthropicClient, AiAssessmentProperties properties) {
        return new ClaudeAssessmentClient(anthropicClient, properties);
    }
}
