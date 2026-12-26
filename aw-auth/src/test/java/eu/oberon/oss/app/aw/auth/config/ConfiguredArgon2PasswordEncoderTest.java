package eu.oberon.oss.app.aw.auth.config;

import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfiguredArgon2PasswordEncoderTest {

    @Test
    void recordsCharsetAndVerifiesHashAfterConfiguredCharsetChanges() {
        PasswordEncoder utf16Encoder = encoder("UTF-16LE");
        String encodedPassword = utf16Encoder.encode("pässword🔐");

        assertTrue(encodedPassword.endsWith("$cs=UTF-16LE"));
        assertTrue(encoder("UTF-8").matches("pässword🔐", encodedPassword));
        assertFalse(encoder("UTF-8").matches("incorrect", encodedPassword));
    }

    @Test
    void verifiesLegacyHashWithoutCharsetMetadataUsingUtf8() {
        PasswordEncoder encoder = encoder("UTF-8");
        String encodedPassword = encoder.encode("pässword🔐");
        String legacyEncodedPassword = encodedPassword.substring(0, encodedPassword.lastIndexOf("$cs="));

        assertTrue(encoder.matches("pässword🔐", legacyEncodedPassword));
    }

    @Test
    void rejectsPasswordsThatCannotBeEncodedWithoutReplacementCollisions() {
        PasswordEncoder encoder = encoder("US-ASCII");

        assertThrows(IllegalArgumentException.class, () -> encoder.encode("pässword"));
        assertFalse(encoder.matches("pässword", encoder("US-ASCII").encode("password")));
    }

    private PasswordEncoder encoder(String charset) {
        return new ConfiguredArgon2PasswordEncoder(() -> new Argon2SettingsDto()
                .argon2Type(Argon2SettingsDto.Argon2TypeEnum.ARGON2ID)
                .argon2Version(Argon2SettingsDto.Argon2VersionEnum.V1_3)
                .argon2Iterations(1)
                .argon2MemoryLimit(1024)
                .argon2Parallelism(1)
                .argon2SaltLength(8)
                .argon2HashLength(16)
                .argon2CharacterSet(charset));
    }
}