package com.capstone.backend.analysis;

import com.capstone.backend.common.AssessmentNotFoundException;
import com.capstone.backend.common.RunNotFoundException;
import com.capstone.backend.detonation.DetonationRun;
import com.capstone.backend.detonation.DetonationRunRepository;
import com.capstone.backend.telemetry.DetonationReport;
import com.capstone.backend.telemetry.TelemetryIngestedEvent;
import com.capstone.backend.telemetry.TelemetryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;

/**
 * Automatically assesses a detonation run once its telemetry is committed: builds a hardened prompt,
 * asks Claude for a structured security assessment, validates it against the evidence, and stores it
 * for the dashboard and the Markdown export.
 *
 * <p>The AI only explains. ATT&CK verdicts stay with the rule-based {@code AttackClassifier}, and
 * nothing the model returns is fed back into those verdicts.
 */
@Service
public class AssessmentService {

    private static final Logger logger = LoggerFactory.getLogger(AssessmentService.class);

    private final RunAssessmentRepository assessmentRepository;
    private final DetonationRunRepository runRepository;
    private final TelemetryService telemetryService;
    private final AssessmentPromptBuilder promptBuilder;
    private final AssessmentValidator validator;
    private final ObjectProvider<AssessmentClient> clientProvider;
    private final AiAssessmentProperties properties;
    private final ObjectMapper objectMapper;

    public AssessmentService(RunAssessmentRepository assessmentRepository,
                             DetonationRunRepository runRepository,
                             TelemetryService telemetryService,
                             AssessmentPromptBuilder promptBuilder,
                             AssessmentValidator validator,
                             ObjectProvider<AssessmentClient> clientProvider,
                             AiAssessmentProperties properties,
                             ObjectMapper objectMapper) {
        this.assessmentRepository = assessmentRepository;
        this.runRepository = runRepository;
        this.telemetryService = telemetryService;
        this.promptBuilder = promptBuilder;
        this.validator = validator;
        this.clientProvider = clientProvider;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Async("analysisExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTelemetryIngested(TelemetryIngestedEvent event) {
        try {
            assess(event.runId());
        } catch (RuntimeException ex) {
            logger.error("AI assessment for run #{} crashed", event.runId(), ex);
        }
    }

    /** Runs one assessment if it is enabled, worthwhile, and within the per-run budget. */
    public Optional<RunAssessment> assess(Long runId) {
        AssessmentClient client = clientProvider.getIfAvailable();
        if (client == null) {
            logger.debug("AI assessment disabled; skipping run #{}", runId);
            return Optional.empty();
        }

        DetonationRun run = runRepository.findById(runId).orElseThrow(() -> new RunNotFoundException(runId));
        DetonationReport report = telemetryService.report(runId);
        if (report.eventCount() == 0) {
            return Optional.empty();
        }

        List<RunAssessment> previous = assessmentRepository.findByDetonationRunIdOrderByCreatedAtDesc(runId);
        boolean alreadyCurrent = previous.stream().anyMatch(a ->
                a.getStatus() == RunAssessment.Status.COMPLETED && a.getEventCount() == report.eventCount());
        if (alreadyCurrent) {
            return Optional.empty();
        }
        if (previous.size() >= properties.getMaxAssessmentsPerRun()) {
            logger.warn("Run #{} reached the AI assessment cap ({}); not calling the API again.",
                    runId, properties.getMaxAssessmentsPerRun());
            return Optional.empty();
        }

        // Save PENDING first so the dashboard can show "점검 중" while the (slow) API call runs.
        // No DB transaction is held open across the network call.
        RunAssessment assessment = assessmentRepository.save(
                RunAssessment.pending(run, report.eventCount(), properties.getModel()));
        try {
            AssessmentPromptBuilder.AssessmentPrompt prompt = promptBuilder.build(report);
            AssessmentClient.Outcome outcome = client.assess(prompt);
            if (outcome.isRefused()) {
                assessment.refuse(outcome.refusalReason(), outcome.inputTokens(), outcome.outputTokens());
                logger.warn("AI assessment for run #{} was refused: {}", runId, outcome.refusalReason());
            } else {
                SecurityAssessment clean = validator.sanitize(outcome.result(), prompt.citableEventIds());
                assessment.complete(objectMapper.writeValueAsString(clean), clean.overallSeverity().name(),
                        outcome.inputTokens(), outcome.outputTokens());
                logger.info("AI assessment for run #{} completed ({} in / {} out tokens).",
                        runId, outcome.inputTokens(), outcome.outputTokens());
            }
        } catch (RuntimeException ex) {
            // Full cause goes to the log; clients only ever see the exception type (no raw API bodies).
            logger.error("AI assessment for run #{} failed", runId, ex);
            assessment.fail("AI 점검 호출 실패 (" + ex.getClass().getSimpleName() + ")");
        }
        return Optional.of(assessmentRepository.save(assessment));
    }

    public AssessmentResponse latest(Long runId) {
        requireRun(runId);
        return assessmentRepository.findFirstByDetonationRunIdOrderByCreatedAtDesc(runId)
                .map(a -> AssessmentResponse.from(runId, a, parse(a)))
                .orElseThrow(() -> new AssessmentNotFoundException(runId));
    }

    public Published latestCompleted(Long runId) {
        requireRun(runId);
        RunAssessment assessment = assessmentRepository
                .findFirstByDetonationRunIdAndStatusOrderByCreatedAtDesc(runId, RunAssessment.Status.COMPLETED)
                .orElseThrow(() -> new AssessmentNotFoundException(runId));
        return new Published(assessment, parse(assessment), telemetryService.report(runId));
    }

    private void requireRun(Long runId) {
        if (!runRepository.existsById(runId)) {
            throw new RunNotFoundException(runId);
        }
    }

    private SecurityAssessment parse(RunAssessment assessment) {
        return assessment.getResultJson() == null
                ? null
                : objectMapper.readValue(assessment.getResultJson(), SecurityAssessment.class);
    }

    /** A completed assessment plus the report it was based on, ready to be rendered. */
    public record Published(RunAssessment assessment, SecurityAssessment result, DetonationReport report) {
    }
}
