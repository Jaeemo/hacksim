package com.capstone.backend.telemetry;

/**
 * Published after a telemetry batch is stored. Downstream consumers (e.g. the AI assessment) listen
 * for it after commit, so the telemetry package never needs to know who reacts to new evidence.
 */
public record TelemetryIngestedEvent(Long runId, int ingestedCount) {
}
