package com.capstone.backend.analysis;

import com.capstone.backend.analysis.SecurityAssessment.Finding;
import com.capstone.backend.analysis.SecurityAssessment.InjectionAttempt;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Server-side check of the model's output before it is stored or shown. The schema guarantees the
 * shape; this guarantees the content is grounded: whatever the model cites must exist in the evidence
 * it was actually given. The model output is untrusted too — it read attacker-controlled strings.
 */
@Component
public class AssessmentValidator {

    /** MITRE ATT&CK technique / sub-technique id, e.g. T1059 or T1547.001. */
    static final Pattern TECHNIQUE_ID = Pattern.compile("^T\\d{4}(\\.\\d{3})?$");

    public SecurityAssessment sanitize(SecurityAssessment raw, Set<Long> citableEventIds) {
        List<Finding> findings = sanitizeFindings(orEmpty(raw.findings()), citableEventIds);

        List<InjectionAttempt> injections = orEmpty(raw.injectionAttempts()).stream()
                .filter(attempt -> attempt.eventId() != null && citableEventIds.contains(attempt.eventId()))
                .toList();

        SecurityAssessment.Severity severity = raw.overallSeverity() != null
                ? raw.overallSeverity()
                : SecurityAssessment.Severity.INFO;

        return new SecurityAssessment(raw.summary(), severity, findings, orEmpty(raw.recommendations()), injections);
    }

    /**
     * Decides what survives when a finding cites evidence the model was never shown, or names a
     * technique id that is not a valid ATT&CK id.
     */
    List<Finding> sanitizeFindings(List<Finding> findings, Set<Long> citableEventIds) {
        // TODO(human): 근거 검증 정책을 구현하세요.
        //   - evidenceEventIds 중 citableEventIds에 없는 id는 어떻게 할까요?
        //   - 유효한 근거가 하나도 남지 않은 finding은 버릴까요, 남겨 둘까요?
        //   - attackTechniqueIds 중 TECHNIQUE_ID 형식이 아닌 값은?
        //   새 Finding(...)을 만들어 반환하세요 (레코드라 불변). null 리스트는 orEmpty()로 다루면 됩니다.
        return findings;
    }

    static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }
}
