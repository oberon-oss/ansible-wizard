package eu.oberon.oss.app.aw.errorhandling;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;

/**
 * Custom authentication entry point for RESTful APIs. Handles unauthorized access attempts by returning a custom error response.
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
@Slf4j
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ErrorResponseFactory errorResponseFactory;

    /**
     * Constructs a RestAuthenticationEntryPoint with the specified ErrorResponseFactory.
     *
     * @param errorResponseFactory the factory for creating error responses
     */
    public RestAuthenticationEntryPoint(ErrorResponseFactory errorResponseFactory) {
        this.errorResponseFactory = errorResponseFactory;
    }

    /**
     * Handles unauthorized access attempts by returning a custom error response.
     *
     * @param request       that resulted in an <code>AuthenticationException</code>
     * @param response      so that the user agent can begin authentication
     * @param authException that caused the invocation
     *
     * @throws IOException If an error occurs while writing the error response details to the header
     * @since 1.0.0
     */
    @Override
    public void commence(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull AuthenticationException authException) throws IOException {
        ErrorResponse error = errorResponseFactory.createErrorResponse(request, HttpStatus.UNAUTHORIZED, "Authentication required");
        LOGGER.info("Authentication failed, correlationId={}", error.correlationId());
        errorResponseFactory.writeErrorResponseDetailsToHeader(request, response, HttpStatus.UNAUTHORIZED, "Authentication required");
    }
}