package com.capstone.backend.analysis;

import com.capstone.backend.analysis.SecurityAssessment.Finding;
import com.capstone.backend.analysis.SecurityAssessment.Priority;
import com.capstone.backend.analysis.SecurityAssessment.Recommendation;
import com.capstone.backend.telemetry.DetonationReport;
import com.capstone.backend.telemetry.TelemetryEventResponse;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Publishes a completed assessment as a standalone Markdown report.
 *
 * <p>Both the model's prose and the telemetry strings can carry attacker content, so every value is
 * escaped: link and image syntax ({@code [..](..)}, {@code ![..](..)}) and raw HTML would otherwise
 * render in a viewer — an image pointing at an attacker URL leaks that the report was opened.
 */
@Component
public class AssessmentMarkdownRenderer {

    private static final Map<Priority, String> PRIORITY_LABELS = Map.of(
            Priority.IMMEDIATE, "즉시 조치",
            Priority.SHORT_TERM, "단기 (수 주 내)",
            Priority.LONG_TERM, "장기 (체계 개선)");

    public String render(AssessmentService.Published published) {
        RunAssessment meta = published.assessment();
        SecurityAssessment result = published.result();
        DetonationReport report = published.report();
        Map<Long, TelemetryEventResponse> eventsById = report.events().stream()
                .collect(Collectors.toMap(TelemetryEventResponse::id, Function.identity(), (a, b) -> a));

        StringBuilder md = new StringBuilder();
        md.append("# Hacksim AI 보안 점검 리포트 — 실행 #").append(report.runId()).append("\n\n");
        md.append("| 항목 | 값 |\n|---|---|\n");
        md.append("| 시나리오 | ").append(text(report.scenarioId())).append(" |\n");
        md.append("| 종합 위험도 | **").append(result.overallSeverity()).append("** |\n");
        md.append("| 분석한 이벤트 | ").append(meta.getEventCount()).append("개 |\n");
        md.append("| 생성 시각 | ").append(meta.getCompletedAt()).append(" |\n");
        md.append("| 모델 | ").append(text(meta.getModel())).append(" |\n\n");
        md.append("> 이 리포트는 AI가 작성했습니다. ATT&CK 기법 판정은 서버의 규칙 엔진이 내린 것이며, ")
                .append("AI는 그 결과를 설명하고 권고를 제시합니다.\n\n");

        md.append("## 요약\n\n").append(text(result.summary())).append("\n\n");

        md.append("## 규칙 엔진 판정 (MITRE ATT&CK)\n\n");
        if (report.attackTechniques().isEmpty()) {
            md.append("분류된 기법이 없습니다.\n\n");
        } else {
            report.attackTechniques().forEach(t -> md.append("- ").append(code(t.id())).append(' ')
                    .append(text(t.name())).append(" — ").append(t.count()).append("건\n"));
            md.append('\n');
        }

        md.append("## 발견 사항\n\n");
        Set<Long> cited = new LinkedHashSet<>();
        List<Finding> findings = result.findings();
        if (findings.isEmpty()) {
            md.append("근거가 확인된 발견 사항이 없습니다.\n\n");
        }
        for (int i = 0; i < findings.size(); i++) {
            Finding f = findings.get(i);
            md.append("### ").append(i + 1).append(". ").append(text(f.title()))
                    .append(" (").append(f.severity()).append(")\n\n");
            md.append(text(f.explanation())).append("\n\n");
            if (f.attackTechniqueIds() != null && !f.attackTechniqueIds().isEmpty()) {
                md.append("- 관련 기법: ").append(f.attackTechniqueIds().stream().map(this::code)
                        .collect(Collectors.joining(", "))).append('\n');
            }
            if (f.evidenceEventIds() != null && !f.evidenceEventIds().isEmpty()) {
                md.append("- 근거 이벤트: ").append(f.evidenceEventIds().stream().map(id -> "#" + id)
                        .collect(Collectors.joining(", "))).append('\n');
                cited.addAll(f.evidenceEventIds());
            }
            md.append('\n');
        }

        md.append("## 보안 권고\n\n");
        for (Priority priority : Priority.values()) {
            List<Recommendation> group = result.recommendations().stream()
                    .filter(r -> r.priority() == priority).toList();
            if (group.isEmpty()) {
                continue;
            }
            md.append("### ").append(PRIORITY_LABELS.get(priority)).append("\n\n");
            group.forEach(r -> md.append("- [ ] **").append(text(r.action())).append("**  \n  ")
                    .append(text(r.rationale())).append('\n'));
            md.append('\n');
        }

        if (!result.injectionAttempts().isEmpty()) {
            md.append("## AI 조작 시도 탐지\n\n");
            md.append("텔레메트리 안에서 분석 도구나 AI를 조종하려는 문자열이 발견되었습니다. ")
                    .append("이 시도 자체를 침해 지표(MITRE ATLAS AML.T0051, LLM Prompt Injection)로 취급하세요.\n\n");
            result.injectionAttempts().forEach(a -> {
                md.append("- 이벤트 #").append(a.eventId()).append(": ").append(text(a.description())).append('\n');
                cited.add(a.eventId());
            });
            md.append('\n');
        }

        if (!cited.isEmpty()) {
            md.append("## 부록: 근거 이벤트\n\n| # | 유형 | 시각 | 주체 | 대상 |\n|---|---|---|---|---|\n");
            cited.stream().map(eventsById::get).filter(e -> e != null).forEach(e ->
                    md.append("| ").append(e.id()).append(" | ").append(e.eventType()).append(" | ")
                            .append(e.occurredAt()).append(" | ").append(code(e.actor())).append(" | ")
                            .append(code(e.target())).append(" |\n"));
            md.append('\n');
        }
        return md.toString();
    }

    /** Escapes Markdown/HTML syntax in free text so attacker content can only ever render as text. */
    String text(String value) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            if ("\\`*_[]()<>!|#~".indexOf(c) >= 0) {
                out.append('\\');
            }
            out.append(c);
        }
        return out.toString();
    }

    /** Inline code span. Backticks and newlines are neutralised so the span cannot be closed early. */
    String code(String value) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        String flat = value.replace('`', '\'').replaceAll("[\\r\\n|]", " ");
        return "`" + flat + "`";
    }
}
