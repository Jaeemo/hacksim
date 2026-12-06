package com.capstone.backend.analysis;

/**
 * The single seam between Hacksim and the model provider. Production uses {@link ClaudeAssessmentClient};
 * tests supply a fake so the pipeline is exercised without paid API calls.
 */
public interface AssessmentClient {

    Outcome assess(AssessmentPromptBuilder.AssessmentPrompt prompt);

    /** Either a parsed result or a refusal; transport and API errors are thrown instead. */
    record Outcome(SecurityAssessment result, String refusalReason, long inputTokens, long outputTokens) {

        public static Outcome completed(SecurityAssessment result, long inputTokens, long outputTokens) {
            return new Outcome(result, null, inputTokens, outputTokens);
        }

        public static Outcome refused(String reason, long inputTokens, long outputTokens) {
            return new Outcome(null, reason, inputTokens, outputTokens);
        }

        public boolean isRefused() {
            return result == null;
        }
    }
}
