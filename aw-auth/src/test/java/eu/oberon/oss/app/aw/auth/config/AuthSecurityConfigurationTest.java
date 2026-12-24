package eu.oberon.oss.app.aw.auth.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthSecurityConfigurationTest {

    @Test
    void authenticatesBootstrapUserWithConfiguredBcryptHash() {
        AuthSecurityConfiguration configuration = new AuthSecurityConfiguration();
        PasswordEncoder passwordEncoder = configuration.passwordEncoder();
        String passwordHash = passwordEncoder.encode("correct-password");
        UserDetailsService userDetailsService = configuration.userDetailsService("bootstrap", passwordHash);
        AuthenticationManager authenticationManager = configuration.authenticationManager(userDetailsService, passwordEncoder);

        var authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken("bootstrap", "correct-password"));

        assertEquals("bootstrap", authentication.getName());
        assertEquals("ROLE_USER", authentication.getAuthorities().iterator().next().getAuthority());
        var incorrectCredentials = new UsernamePasswordAuthenticationToken("bootstrap", "incorrect-password");
        assertThrows(BadCredentialsException.class, () -> authenticationManager.authenticate(incorrectCredentials));
    }

    @Test
    void rejectsMalformedBcryptPasswordHash() {
        AuthSecurityConfiguration configuration = new AuthSecurityConfiguration();

        assertThrows(IllegalStateException.class, () -> configuration.userDetailsService("bootstrap", "plaintext"));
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
}