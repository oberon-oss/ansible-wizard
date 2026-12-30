package eu.oberon.oss.app.aw.errorhandling;

import eu.oberon.oss.app.aw.errorhandling.exceptions.AbstractException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.event.Level;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Handles all exceptions not explicitly handled by REST controllers.
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
@Slf4j
@RestControllerAdvice
public class DefaultExceptionHandler {

    private final ErrorResponseFactory errorResponseFactory;

    /**
     * DefaultExceptionHandler constructor.
     *
     * @param errorResponseFactory The error response factory
     *
     * @since 1.0.0
     */
    public DefaultExceptionHandler(ErrorResponseFactory errorResponseFactory) {
        this.errorResponseFactory = errorResponseFactory;
    }

    /**
     * Handles all exceptions that are derived from {@link AbstractException}.
     *
     * @param ex The exception to handle
     *
     * @return A ResponseEntity with the status code specified in the exception
     *
     * @since 1.0.0
     */
    @ExceptionHandler(AbstractException.class)
    ResponseEntity<ErrorResponse> handleAbstractException(AbstractException ex, HttpServletRequest request) {
        var response = errorResponseFactory.createErrorResponseEntity(request, ex.getStatus(), safeMessage(ex.getMessage()));
        logMessage(Level.WARN, ex.getStatus(), REQUEST_FAILED, response.getBody(), ex);
        return response;
    }

    /**
     *
     * @return A ResponseEntity with UNAUTHORIZED status
     *
     * @since 1.0.0
     */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ErrorResponse> handleAuthenticationException(HttpServletRequest request) {
        var response = errorResponseFactory.createErrorResponseEntity(request, HttpStatus.UNAUTHORIZED, "Authentication failed");
        logMessage(Level.INFO, null, "Authentication failed", response.getBody(), null);
        return response;
    }

    /**
     * Catch all other exceptions not specifically handled by previous methods.
     *
     * @return A ResponseEntity with INTERNAL_SERVER_ERROR status
     *
     * @since 1.0.0
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> handleException(Exception exception, HttpServletRequest request) {
        if (exception instanceof org.springframework.web.ErrorResponse springError) {
            HttpStatus status = HttpStatus.valueOf(springError.getStatusCode().value());
            var response = errorResponseFactory.createErrorResponseEntity(request, status, safeMessage(springError.getBody().getDetail()));
            logMessage(Level.WARN, status, REQUEST_FAILED, response.getBody(), null);
            return response;
        }
        var response = errorResponseFactory.createErrorResponseEntity(request, HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
        logMessage(Level.ERROR, null, REQUEST_FAILED, response.getBody(), exception);

        return response;
    }

    private static final String REQUEST_FAILED = "Request failed";
    private static final String WITH_STATUS = "{} with status {}, correlationId={}";
    private static final String WITHOUT_STATUS = "{}, correlationId={}";

    /**
     * Logs a message with the given level, status, message, error response, and exception.
     *
     * @param level         the logging level
     * @param status        the HTTP status
     * @param message       the message to log
     * @param errorResponse the error response
     * @param ex            the exception
     *
     * @since 1.0.0
     */
    private void logMessage(Level level, HttpStatus status, String message, ErrorResponse errorResponse, Exception ex) {
        String id = errorResponse != null ? errorResponse.correlationId().toString() : "<unknown>";

        LoggingEventBuilder builder = LOGGER.atLevel(level);
        if (ex != null) {
            builder = builder.setCause(ex);
        }

        if (status != null) {
            builder.log(WITH_STATUS, message, status.value(), id);
        } else {
            builder.log(WITHOUT_STATUS, message, id);
        }
    }

    private static String safeMessage(String message) {
        return message == null || message.isBlank() ? REQUEST_FAILED : message;
    }
}
