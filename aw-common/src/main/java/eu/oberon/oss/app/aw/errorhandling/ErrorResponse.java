package eu.oberon.oss.app.aw.errorhandling;

import lombok.NonNull;
import org.springframework.http.HttpStatus;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.StdSerializer;

import java.util.UUID;

/**
 * Represents an error response.
 *
 * @param status        the HTTP status
 * @param severity      the error severity
 * @param correlationId the correlation ID
 * @param message       the error message
 *
 * @author TigerLilly64
 * @since 1.0.0
 */
public record ErrorResponse(
        @JsonSerialize(using = HttpStatusJsonSerializer.class) HttpStatus status,
        SeverityType severity,
        UUID correlationId,
        String message
) {
    @Override
    public @NonNull String toString() {
        return "ErrorResponse{" +
                "status=" + status +
                ", severity=" + severity +
                ", correlationId=" + correlationId +
                ", message='" + message + '\'' +
                '}';
    }

    /**
     * Serializer for {@link HttpStatus} to JSON.
     *
     * @author TigerLilly64
     * @since 1.0.0
     */
    static class HttpStatusJsonSerializer extends StdSerializer<HttpStatus> {

        /**
         * Constructs a new instance of {@link HttpStatusJsonSerializer}.
         */
        HttpStatusJsonSerializer() {
            super(HttpStatus.class);
        }

        @Override
        public void serialize(HttpStatus status, JsonGenerator generator, SerializationContext context) {
            generator.writeNumber(status.value());
        }
    }
}