package eu.oberon.oss.app.aw.errorhandling.exceptions;

import org.springframework.http.HttpStatus;

public class ResourceAlreadyExistsException extends AbstractException {
    public ResourceAlreadyExistsException(String message) {
        super(message, HttpStatus.CONFLICT);
    }
}
