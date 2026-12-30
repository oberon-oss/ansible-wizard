package eu.oberon.oss.app.aw.errorhandling;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ErrorResponseTest {

    @Test
    void statusIsAnHttpStatusAndSerializesAsItsNumericCode() throws Exception {
        ErrorResponse response = new ErrorResponse(HttpStatus.UNAUTHORIZED, SeverityType.WARNING,
                UUID.fromString("00000000-0000-0000-0000-000000000001"), "Authentication failed");

        String json = new ObjectMapper().writeValueAsString(response);

        assertEquals(HttpStatus.UNAUTHORIZED, response.status());
        assertTrue(json.contains("\"status\":401"));
        assertFalse(json.contains("\"status\":\"UNAUTHORIZED\""));
    }
}