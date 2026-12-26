package eu.oberon.oss.app.aw.auth.repository;

import eu.oberon.oss.app.aw.auth.config.PasswordValidatorParameters;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import generated.eu.oberon.oss.app.aw.auth.model.PasswordValidatorParametersDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SettingsRepositoryTest {

    private EmbeddedDatabase database;
    private JdbcTemplate jdbcTemplate;
    private SettingsRepository repository;

    @BeforeEach
    void setUp() {
        database = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).build();
        jdbcTemplate = new JdbcTemplate(database);
        jdbcTemplate.execute("CREATE TABLE auth_security_settings (" +
                "id SMALLINT PRIMARY KEY, version BIGINT NOT NULL, " +
                "argon2_type INTEGER NOT NULL, argon2_version INTEGER NOT NULL, argon2_iterations INTEGER NOT NULL, " +
                "argon2_memory_limit INTEGER NOT NULL, argon2_parallelism INTEGER NOT NULL, " +
                "argon2_salt_length INTEGER NOT NULL, argon2_hash_length INTEGER NOT NULL, " +
                "argon2_character_set VARCHAR(64) NOT NULL, min_upper_case_letters INTEGER NOT NULL, " +
                "min_lower_case_letters INTEGER NOT NULL, min_digits INTEGER NOT NULL, min_symbols INTEGER NOT NULL, " +
                "min_password_length INTEGER NOT NULL, max_password_length INTEGER NOT NULL, " +
                "lower_case_characters TEXT NOT NULL, upper_case_characters TEXT NOT NULL, " +
                "digits_characters TEXT NOT NULL, symbols_characters TEXT NOT NULL, " +
                "updated_at TIMESTAMP WITH TIME ZONE NOT NULL, updated_by VARCHAR(255) NOT NULL)");
        jdbcTemplate.update("INSERT INTO auth_security_settings VALUES (1, 0, 2, 19, 20, 1024, 8, 16, 48, " +
                "'UTF-8', 1, 1, 1, 1, 8, 100, 'abcdefghijklmnopqrstuvwxyz', 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', " +
                "'012345678', '!#$%&*+,-./:;<=>?^_~', CURRENT_TIMESTAMP, 'system')");
        repository = new SettingsRepository(jdbcTemplate);
    }

    @AfterEach
    void tearDown() {
        database.shutdown();
    }

    @Test
    void retrievesArgon2AndPasswordValidationSettings() {
        Argon2SettingsDto argon2Settings = repository.getArgon2Settings();
        PasswordValidatorParametersDto passwordParameters = repository.getPasswordValidationParameters();
        PasswordValidatorParameters validatorParameters = new PasswordValidatorParameters(repository);

        assertEquals(Argon2SettingsDto.Argon2TypeEnum.ARGON2ID, argon2Settings.getArgon2Type());
        assertEquals(Argon2SettingsDto.Argon2VersionEnum.V1_3, argon2Settings.getArgon2Version());
        assertEquals(20, argon2Settings.getArgon2Iterations());
        assertEquals(1024, argon2Settings.getArgon2MemoryLimit());
        assertEquals(8, argon2Settings.getArgon2Parallelism());
        assertEquals(16, argon2Settings.getArgon2SaltLength());
        assertEquals(48, argon2Settings.getArgon2HashLength());
        assertEquals("UTF-8", argon2Settings.getArgon2CharacterSet());
        assertEquals(8, passwordParameters.getMinimumPasswordLength());
        assertEquals(100, passwordParameters.getMaximumPasswordLength());
        assertEquals(1, passwordParameters.getMinimumLowercaseCharacters());
        assertEquals(1, passwordParameters.getMinimumUppercaseCharacters());
        assertEquals(1, passwordParameters.getMinimumNumericCharacters());
        assertEquals(1, passwordParameters.getMinimumSpecialCharacters());
        assertEquals(1, validatorParameters.getMinUpperCaseLetters());
        assertEquals(1, validatorParameters.getMinLowerCaseLetters());
        assertEquals(1, validatorParameters.getMinDigits());
        assertEquals(1, validatorParameters.getMinSymbols());
        assertEquals(8, validatorParameters.getMinPasswordLength());
        assertEquals(100, validatorParameters.getMaxPasswordLength());
        assertEquals("abcdefghijklmnopqrstuvwxyz", validatorParameters.getLowerCaseCharacters());
        assertEquals("ABCDEFGHIJKLMNOPQRSTUVWXYZ", validatorParameters.getUpperCaseCharacters());
        assertEquals("012345678", validatorParameters.getDigitsCharacters());
        assertEquals("!#$%&*+,-./:;<=>?^_~", validatorParameters.getSymbolsCharacters());
    }

    @Test
    void storesArgon2AndPasswordValidationSettingsAndUpdatesAuditMetadata() {
        Argon2SettingsDto argon2Settings = new Argon2SettingsDto()
                .argon2Type(Argon2SettingsDto.Argon2TypeEnum.ARGON2I)
                .argon2Version(Argon2SettingsDto.Argon2VersionEnum.V1_0)
                .argon2Iterations(3)
                .argon2MemoryLimit(2048)
                .argon2Parallelism(2)
                .argon2SaltLength(24)
                .argon2HashLength(64)
                .argon2CharacterSet("UTF-16LE");
        PasswordValidatorParametersDto passwordParameters = new PasswordValidatorParametersDto()
                .minimumPasswordLength(12)
                .maximumPasswordLength(72)
                .minimumLowercaseCharacters(2)
                .minimumUppercaseCharacters(2)
                .minimumNumericCharacters(2)
                .minimumSpecialCharacters(2)
                .lowerCaseCharacters("abcdefghijklmno")
                .upperCaseCharacters("ABCDEFGHIJKLMNO")
                .digitsCharacters("0123456789")
                .symbolsCharacters("!@#$%^&*()");

        repository.updateArgon2Settings(argon2Settings, "auth-admin");
        repository.savePasswordValidationParameters(passwordParameters, "auth-admin");
        PasswordValidatorParameters updatedValidatorParameters = new PasswordValidatorParameters(repository);

        assertEquals(argon2Settings, repository.getArgon2Settings());
        assertEquals(passwordParameters, repository.getPasswordValidationParameters());
        assertEquals(12, updatedValidatorParameters.getMinPasswordLength());
        assertEquals(72, updatedValidatorParameters.getMaxPasswordLength());
        assertEquals(2, updatedValidatorParameters.getMinLowerCaseLetters());
        assertEquals(2, updatedValidatorParameters.getMinUpperCaseLetters());
        assertEquals(2, updatedValidatorParameters.getMinDigits());
        assertEquals(2, updatedValidatorParameters.getMinSymbols());
        assertEquals("abcdefghijklmno", updatedValidatorParameters.getLowerCaseCharacters());
        assertEquals("ABCDEFGHIJKLMNO", updatedValidatorParameters.getUpperCaseCharacters());
        assertEquals("0123456789", updatedValidatorParameters.getDigitsCharacters());
        assertEquals("!@#$%^&*()", updatedValidatorParameters.getSymbolsCharacters());
        assertEquals("UTF-16LE", repository.getArgon2Settings().getArgon2CharacterSet());
        assertEquals(2L, jdbcTemplate.queryForObject(
                "SELECT version FROM auth_security_settings WHERE id = 1", Long.class));
        assertEquals("auth-admin", jdbcTemplate.queryForObject(
                "SELECT updated_by FROM auth_security_settings WHERE id = 1", String.class));
        assertEquals("UTF-16LE", jdbcTemplate.queryForObject(
                "SELECT argon2_character_set FROM auth_security_settings WHERE id = 1", String.class));
        assertEquals("abcdefghijklmno", jdbcTemplate.queryForObject(
                "SELECT lower_case_characters FROM auth_security_settings WHERE id = 1", String.class));
    }
}