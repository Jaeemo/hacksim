package com.capstone.backend.analysis;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.RefusalStopDetails;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import com.anthropic.models.messages.StructuredTextBlock;

/**
 * Calls Claude with a structured-output schema derived from {@link SecurityAssessment}. Opus 5.5 always
 * thinks (adaptive) and defaults to medium effort, which suits a one-shot analysis like this.
 */
public class ClaudeAssessmentClient implements AssessmentClient {

    private final AnthropicClient client;
    private final AiAssessmentProperties properties;

    public ClaudeAssessmentClient(AnthropicClient client, AiAssessmentProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public Outcome assess(AssessmentPromptBuilder.AssessmentPrompt prompt) {
        StructuredMessageCreateParams<SecurityAssessment> params = MessageCreateParams.builder()
                .model(properties.getModel())
                .maxTokens(properties.getMaxTokens())
                .system(prompt.system())
                .outputConfig(SecurityAssessment.class)
                .addUserMessage(prompt.user())
                .build();

        StructuredMessage<SecurityAssessment> response = client.messages().create(params);
        long in = response.usage().inputTokens();
        long out = response.usage().outputTokens();

        // Malware command lines can trip the cyber safety classifier. A refusal is a normal outcome:
        // the rule-based report still stands, the assessment just records why there is no AI text.
        if (response.stopReason().filter(StopReason.REFUSAL::equals).isPresent()) {
            String reason = response.stopDetails()
                    .map(ClaudeAssessmentClient::describe)
                    .orElse("모델이 이 요청에 대한 응답을 거절했습니다.");
            return Outcome.refused(reason, in, out);
        }
        if (response.stopReason().filter(StopReason.MAX_TOKENS::equals).isPresent()) {
            throw new IllegalStateException("Assessment output was truncated at max_tokens.");
        }

        SecurityAssessment result = response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(StructuredTextBlock::text)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Response contained no structured text block."));
        return Outcome.completed(result, in, out);
    }

    private static String describe(RefusalStopDetails details) {
        String category = details.category().map(Object::toString).orElse("unknown");
        return details.explanation()
                .map(explanation -> "[" + category + "] " + explanation)
                .orElse("[" + category + "] 모델이 응답을 거절했습니다.");
    }
}
