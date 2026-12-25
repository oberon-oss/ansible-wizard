package eu.oberon.oss.app.aw.auth.config;

import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthSecurityConfigurationTest {

    @Test
    void readsArgon2ParametersFromEnvironmentVariables() {
        MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource("test-environment", Map.of(
                "AW_AUTH_ENCRYPTION_ARGON2_TYPE", "1",
                "AW_AUTH_ENCRYPTION_ARGON2_VERSION", "16",
                "AW_AUTH_ENCRYPTION_ARGON2_ITERATIONS", "2",
                "AW_AUTH_ENCRYPTION_ARGON2_MEMORY_LIMIT", "2048",
                "AW_AUTH_ENCRYPTION_ARGON2_PARALLELISM", "2",
                "AW_AUTH_ENCRYPTION_ARGON2_SALT_LENGTH", "12",
                "AW_AUTH_ENCRYPTION_ARGON2_HASH_LENGTH", "32",
                "AW_AUTH_ENCRYPTION_ARGON2_CHAR_SET", "UTF-16LE")));

        Argon2EncryptionParameters parameters = new Argon2EncryptionParameters(environment);

        assertEquals(1, parameters.getArgon2Type());
        assertEquals(16, parameters.getArgon2Version());
        assertEquals(2, parameters.getArgon2Iterations());
        assertEquals(2048, parameters.getArgon2MemoryLimit());
        assertEquals(2, parameters.getArgon2Parallelism());
        assertEquals(12, parameters.getArgon2SaltLength());
        assertEquals(32, parameters.getArgon2HashLength());
        assertEquals(StandardCharsets.UTF_16LE, parameters.getArgon2CharSet());
    }

    @Test
    void authenticatesDatabaseUserWithItsStoredArgon2HashAndRole() {
        AuthSecurityConfiguration configuration = new AuthSecurityConfiguration();
        PasswordEncoder passwordEncoder = configuration.passwordEncoder(testParameters());
        String passwordHash = passwordEncoder.encode("correct-password");
        assertTrue(passwordHash.startsWith("$argon2id$v=19$m=1024,t=1,p=1$"));
        assertTrue(passwordEncoder.matches("correct-password", passwordHash));
        assertFalse(passwordEncoder.matches("incorrect-password", passwordHash));
        AuthUserRepository repository = mock(AuthUserRepository.class);
        when(repository.findByUsername("bootstrap")).thenReturn(Optional.of(
                new AuthUser(1, "bootstrap", passwordHash, true, false, List.of("user-admin"))));
        UserDetailsService userDetailsService = configuration.userDetailsService(repository);
        AuthenticationManager authenticationManager = configuration.authenticationManager(userDetailsService, passwordEncoder);

        var authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken("bootstrap", "correct-password"));

        assertEquals("bootstrap", authentication.getName());
        assertEquals("ROLE_user-admin", authentication.getAuthorities().iterator().next().getAuthority());
        var incorrectCredentials = new UsernamePasswordAuthenticationToken("bootstrap", "incorrect-password");
        assertThrows(BadCredentialsException.class, () -> authenticationManager.authenticate(incorrectCredentials));
    }

    @Test
    void rejectsMismatchedJwtSigningKeys() throws Exception {
        KeyPair signingKeyPair = generateKeyPair();
        KeyPair unrelatedKeyPair = generateKeyPair();
        String signingPrivateKey = Base64.getEncoder().encodeToString(signingKeyPair.getPrivate().getEncoded());
        String unrelatedPublicKey = Base64.getEncoder().encodeToString(unrelatedKeyPair.getPublic().getEncoded());

        assertThrows(IllegalStateException.class, () -> JwtKeyUtils.readKeyPair(signingPrivateKey, unrelatedPublicKey));
    }

    private KeyPair generateKeyPair() throws java.security.GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private Argon2EncryptionParameters testParameters() {
        return new Argon2EncryptionParameters(new MockEnvironment()
                .withProperty("aw.auth.encryption.argon2.iterations", "1")
                .withProperty("aw.auth.encryption.argon2.memory.limit", "1024")
                .withProperty("aw.auth.encryption.argon2.parallelism", "1")
                .withProperty("aw.auth.encryption.argon2.salt.length", "8")
                .withProperty("aw.auth.encryption.argon2.hash.length", "16"));
    }
}