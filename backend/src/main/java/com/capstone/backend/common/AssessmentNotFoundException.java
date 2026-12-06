package com.capstone.backend.common;

public class AssessmentNotFoundException extends RuntimeException {

    public AssessmentNotFoundException(Long runId) {
        super("No AI assessment for run #" + runId + " yet.");
    }
}
