package eu.oberon.oss.app.aw.auth.controller;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import eu.oberon.oss.app.aw.auth.service.AuthenticationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private static final Instant NOW = Instant.now();
    private static final KeyPair KEY_PAIR = generateKeyPair();

    @Mock
    private AuthenticationManager authenticationManager;

    private MockMvc mockMvc;
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp() {
        var rsaKey = new RSAKey.Builder((RSAPublicKey) KEY_PAIR.getPublic())
                .privateKey((RSAPrivateKey) KEY_PAIR.getPrivate())
                .build();
        var jwtEncoder = new NimbusJwtEncoder(
                new ImmutableJWKSet<SecurityContext>(new JWKSet(rsaKey)));
        var authenticationService = new AuthenticationService(authenticationManager, jwtEncoder,
                Clock.fixed(NOW, ZoneOffset.UTC), "ansible-wizard-auth", "ansible-wizard-api", 900);
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authenticationService))
                .setControllerAdvice(new AuthenticationExceptionHandler())
                .build();
        jwtDecoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY_PAIR.getPublic()).build();
    }

    @Test
    void authenticatesAndReturnsSignedTokenWithExpectedClaims() throws Exception {
        Authentication authenticated = new UsernamePasswordAuthenticationToken("bootstrap", "password",
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticated);

        var result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"bootstrap\",\"password\":\"password\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String token = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
        var decoded = jwtDecoder.decode(token);
        assertEquals("bootstrap", decoded.getSubject());
        assertEquals("ansible-wizard-auth", decoded.getClaimAsString("iss"));
        assertEquals(List.of("ansible-wizard-api"), decoded.getAudience());
        assertEquals(NOW.truncatedTo(java.time.temporal.ChronoUnit.SECONDS).plusSeconds(900), decoded.getExpiresAt());
        assertEquals(List.of("ROLE_USER"), decoded.getClaimAsStringList("roles"));
        assertEquals("Bearer", JsonPath.read(result.getResponse().getContentAsString(), "$.tokenType"));
        assertEquals(900, (int) JsonPath.read(result.getResponse().getContentAsString(), "$.expiresIn"));
    }

    @Test
    void returnsUnauthorizedForIncorrectCredentials() throws Exception {
        doThrow(new BadCredentialsException("Invalid username or password"))
                .when(authenticationManager).authenticate(any(Authentication.class));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"bootstrap\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsUnauthorizedForBlankCredentials() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\" \",\"password\":\"\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsNonPositiveTokenLifetime() {
        Clock clock = Clock.systemUTC();

        assertThrows(IllegalArgumentException.class, () -> new AuthenticationService(authenticationManager,
                null, clock, "issuer", "audience", 0));
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (java.security.GeneralSecurityException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }
}