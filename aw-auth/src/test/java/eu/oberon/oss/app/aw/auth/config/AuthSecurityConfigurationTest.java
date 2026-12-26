package eu.oberon.oss.app.aw.auth.config;

import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthSecurityConfigurationTest {

    @Test
    void usesPersistedArgon2ParametersForNewPasswordHashes() {
        AuthSecurityConfiguration configuration = new AuthSecurityConfiguration();
        SettingsRepository settingsRepository = mock(SettingsRepository.class);
        when(settingsRepository.getArgon2Settings()).thenReturn(testSettings("UTF-16LE")
                .argon2Type(Argon2SettingsDto.Argon2TypeEnum.ARGON2I)
                .argon2Version(Argon2SettingsDto.Argon2VersionEnum.V1_0)
                .argon2Iterations(2)
                .argon2MemoryLimit(2048)
                .argon2Parallelism(2)
                .argon2SaltLength(12)
                .argon2HashLength(32));

        PasswordEncoder passwordEncoder = configuration.passwordEncoder(settingsRepository);
        String encodedPassword = passwordEncoder.encode("pässword🔐");

        assertTrue(encodedPassword.startsWith("$argon2i$v=16$m=2048,t=2,p=2$"));
        assertTrue(encodedPassword.endsWith("$cs=UTF-16LE"));
    }

    @Test
    void authenticatesDatabaseUserWithItsStoredArgon2HashAndRole() {
        AuthSecurityConfiguration configuration = new AuthSecurityConfiguration();
        PasswordEncoder passwordEncoder = new ConfiguredArgon2PasswordEncoder(
                () -> testSettings("UTF-8"));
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
    void usesPersistedCharsetForEachNewPasswordHash() {
        AuthSecurityConfiguration configuration = new AuthSecurityConfiguration();
        SettingsRepository settingsRepository = mock(SettingsRepository.class);
        when(settingsRepository.getArgon2Settings()).thenReturn(
                testSettings("UTF-16LE"), testSettings("UTF-8"));

        PasswordEncoder passwordEncoder = configuration.passwordEncoder(settingsRepository);
        String utf16Hash = passwordEncoder.encode("pässword🔐");
        String utf8Hash = passwordEncoder.encode("pässword🔐");

        assertTrue(utf16Hash.endsWith("$cs=UTF-16LE"));
        assertTrue(utf8Hash.endsWith("$cs=UTF-8"));
        assertTrue(passwordEncoder.matches("pässword🔐", utf16Hash));
        assertTrue(passwordEncoder.matches("pässword🔐", utf8Hash));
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

    private Argon2SettingsDto testSettings(String charset) {
        return new Argon2SettingsDto()
                .argon2Type(Argon2SettingsDto.Argon2TypeEnum.ARGON2ID)
                .argon2Version(Argon2SettingsDto.Argon2VersionEnum.V1_3)
                .argon2Iterations(1)
                .argon2MemoryLimit(1024)
                .argon2Parallelism(1)
                .argon2SaltLength(8)
                .argon2HashLength(16)
                .argon2CharacterSet(charset);
    }
}