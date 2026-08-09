package com.capstone.backend.common;

public class RunNotFoundException extends RuntimeException {

    public RunNotFoundException(Long runId) {
        super("Detonation run not found: " + runId);
    }
}
