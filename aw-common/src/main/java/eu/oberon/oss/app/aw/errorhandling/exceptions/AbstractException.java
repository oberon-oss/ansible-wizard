package eu.oberon.oss.app.aw.errorhandling.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

public abstract class AbstractException extends RuntimeException {
    @Getter
    private final HttpStatus status;

    protected AbstractException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }
}
