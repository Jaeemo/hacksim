package com.capstone.backend.analysis;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * Read-only: assessments are only ever created by the post-ingest pipeline, never by a client request,
 * so no public endpoint can be used to spend API credit.
 */
@RestController
@RequestMapping("/api/runs")
public class AssessmentController {

    private static final MediaType MARKDOWN = new MediaType("text", "markdown", StandardCharsets.UTF_8);

    private final AssessmentService assessmentService;
    private final AssessmentMarkdownRenderer markdownRenderer;

    public AssessmentController(AssessmentService assessmentService, AssessmentMarkdownRenderer markdownRenderer) {
        this.assessmentService = assessmentService;
        this.markdownRenderer = markdownRenderer;
    }

    @GetMapping("/{runId}/assessment")
    public AssessmentResponse latest(@PathVariable Long runId) {
        return assessmentService.latest(runId);
    }

    @GetMapping("/{runId}/assessment/markdown")
    public ResponseEntity<String> markdown(@PathVariable Long runId) {
        String body = markdownRenderer.render(assessmentService.latestCompleted(runId));
        return ResponseEntity.ok()
                .contentType(MARKDOWN)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("hacksim-run-" + runId + "-assessment.md").build().toString())
                .body(body);
    }
}
