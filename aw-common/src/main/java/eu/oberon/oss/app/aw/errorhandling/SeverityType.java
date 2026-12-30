package eu.oberon.oss.app.aw.errorhandling;

import lombok.Getter;

public enum SeverityType {
    UNSPECIFIED(0),
    INFO(10),
    STATUS(20),
    COMPLETION(30),
    DIAGNOSTIC(70),
    WARNING(90),
    ERROR(95),
    FATAL_ERROR(99),

    // End of entries
    ;

    @Getter
    private final int severityLevel;

    SeverityType(int severityLevel) {
        this.severityLevel = severityLevel;
    }
}
