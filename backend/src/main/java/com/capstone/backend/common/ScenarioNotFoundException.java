package com.capstone.backend.common;

public class ScenarioNotFoundException extends RuntimeException {

    public ScenarioNotFoundException(String simulationType) {
        super("Invalid simulation type: " + simulationType);
    }
}
