package com.saludvital.integration.processor;

public class CsvValidationResult {

    private final boolean valid;
    private final String reason;

    private CsvValidationResult(boolean valid, String reason) {
        this.valid = valid;
        this.reason = reason;
    }

    public static CsvValidationResult ok() {
        return new CsvValidationResult(true, null);
    }

    public static CsvValidationResult fail(String reason) {
        return new CsvValidationResult(false, reason);
    }

    public boolean isValid() {
        return valid;
    }

    public String getReason() {
        return reason;
    }
}
