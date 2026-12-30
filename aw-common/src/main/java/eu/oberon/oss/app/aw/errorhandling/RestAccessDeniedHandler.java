package eu.oberon.oss.app.aw.errorhandling;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/**
 * Handles access denied exceptions by returning a custom error response.
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
@Slf4j
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ErrorResponseFactory errorResponseFactory;

    /**
     * Constructs a RestAccessDeniedHandler with the specified ErrorResponseFactory.
     *
     * @param errorResponseFactory the factory for creating error responses
     *
     * @since 1.0.0
     */
    public RestAccessDeniedHandler(ErrorResponseFactory errorResponseFactory) {
        this.errorResponseFactory = errorResponseFactory;
    }

    @Override
    public void handle(@NonNull HttpServletRequest request,
                       @NonNull HttpServletResponse response,
                       @NonNull AccessDeniedException accessDeniedException) throws IOException {
        ErrorResponse error = errorResponseFactory.createErrorResponse(request, HttpStatus.FORBIDDEN, "Access denied");
        LOGGER.info("Access denied, correlationId={}", error.correlationId());
        errorResponseFactory.writeErrorResponseDetailsToHeader(request, response, HttpStatus.FORBIDDEN, "Access denied");
    }
}