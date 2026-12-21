package eu.oberon.oss.app.aw.errorhandling;

import lombok.Getter;

public enum SeverityType {
    UNSPECIFIED(0),
    FATAL_ERROR(99),

    // End of entries
    ;

    @Getter
    private final int severityLevel;

    SeverityType(int severityLevel) {
        this.severityLevel = severityLevel;
    }
}
