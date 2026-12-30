package eu.oberon.oss.app.aw.errorhandling;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.UUID;

/**
 * Factory for creating error responses.
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
public class ErrorResponseFactory {

    /**
     * Header name for the correlation ID.
     */
    public static final String CORRELATION_ID_HEADER = "X-Correlation-ID";


    private static final String CORRELATION_ID_ATTRIBUTE = ErrorResponseFactory.class.getName() + ".correlationId";

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Creates an error response.
     *
     * @param request the HTTP request
     * @param status  the HTTP status
     * @param message the error message
     *
     * @return the error response
     *
     * @since 1.0.0
     */
    public ErrorResponse createErrorResponse(HttpServletRequest request, HttpStatus status, String message) {
        UUID correlationId = (UUID) request.getAttribute(CORRELATION_ID_ATTRIBUTE);
        if (correlationId == null) {
            correlationId = UUID.randomUUID();
            request.setAttribute(CORRELATION_ID_ATTRIBUTE, correlationId);
        }
        SeverityType severity = status.is5xxServerError() ? SeverityType.ERROR : SeverityType.WARNING;
        return new ErrorResponse(status, severity, correlationId, message);
    }

    /**
     * Creates an error response entity.
     *
     * @param request the HTTP request
     * @param status  the HTTP status
     * @param message the error message
     *
     * @return the error response entity
     *
     * @since 1.0.0
     */
    public ResponseEntity<ErrorResponse> createErrorResponseEntity(HttpServletRequest request, HttpStatus status, String message) {
        ErrorResponse error = createErrorResponse(request, status, message);
        return ResponseEntity.status(status)
                .header(CORRELATION_ID_HEADER, error.correlationId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(error);
    }

    /**
     * Writes error response details to the HTTP response header.
     *
     * @param request  the HTTP request
     * @param response the HTTP response
     * @param status   the HTTP status
     * @param message  the error message
     *
     * @throws IOException if an I/O error occurs
     * @since 1.0.0
     */
    public void writeErrorResponseDetailsToHeader(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String message) throws IOException {
        ErrorResponse error = createErrorResponse(request, status, message);
        response.setStatus(status.value());
        if (status.value() == HttpStatus.UNAUTHORIZED.value()) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        response.setHeader(CORRELATION_ID_HEADER, error.correlationId().toString());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), error);
    }
}