package eu.oberon.oss.app.aw.auth.repository;

import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import generated.eu.oberon.oss.app.aw.auth.model.PasswordValidatorParametersDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.nio.charset.Charset;
import java.util.Objects;

@Repository
public class SettingsRepository {

    public record PasswordValidatorSettings(int minUpperCaseLetters, int minLowerCaseLetters, int minDigits,
                                            int minSymbols, int minPasswordLength, int maxPasswordLength,
                                            String lowerCaseCharacters, String upperCaseCharacters,
                                            String digitsCharacters, String symbolsCharacters) {
    }

    private static final String SETTINGS_SELECT = "SELECT argon2_type, argon2_version, argon2_iterations, " +
            "argon2_memory_limit, argon2_parallelism, argon2_salt_length, argon2_hash_length, argon2_character_set, " +
            "min_upper_case_letters, min_lower_case_letters, min_digits, min_symbols, " +
            "min_password_length, max_password_length, lower_case_characters, upper_case_characters, " +
            "digits_characters, symbols_characters FROM auth_security_settings WHERE id = 1";

    private final JdbcTemplate jdbcTemplate;

    public SettingsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Argon2SettingsDto getArgon2Settings() {
        return jdbcTemplate.queryForObject(SETTINGS_SELECT,
                (resultSet, _) -> new Argon2SettingsDto()
                        .argon2Type(switch (resultSet.getInt("argon2_type")) {
                            case 0 -> Argon2SettingsDto.Argon2TypeEnum.ARGON2D;
                            case 1 -> Argon2SettingsDto.Argon2TypeEnum.ARGON2I;
                            case 2 -> Argon2SettingsDto.Argon2TypeEnum.ARGON2ID;
                            default -> throw new IllegalStateException("Unsupported Argon2 type");
                        })
                        .argon2Version(switch (resultSet.getInt("argon2_version")) {
                            case 16 -> Argon2SettingsDto.Argon2VersionEnum.V1_0;
                            case 19 -> Argon2SettingsDto.Argon2VersionEnum.V1_3;
                            default -> throw new IllegalStateException("Unsupported Argon2 version");
                        })
                        .argon2Iterations(resultSet.getInt("argon2_iterations"))
                        .argon2MemoryLimit(resultSet.getInt("argon2_memory_limit"))
                        .argon2Parallelism(resultSet.getInt("argon2_parallelism"))
                        .argon2SaltLength(resultSet.getInt("argon2_salt_length"))
                        .argon2HashLength(resultSet.getInt("argon2_hash_length"))
                        .argon2CharacterSet(resultSet.getString("argon2_character_set")));
    }

    public PasswordValidatorParametersDto getPasswordValidationParameters() {
        return jdbcTemplate.queryForObject(SETTINGS_SELECT,
                (resultSet, _) -> new PasswordValidatorParametersDto()
                        .minimumPasswordLength(resultSet.getInt("min_password_length"))
                        .maximumPasswordLength(resultSet.getInt("max_password_length"))
                        .minimumLowercaseCharacters(resultSet.getInt("min_lower_case_letters"))
                        .minimumUppercaseCharacters(resultSet.getInt("min_upper_case_letters"))
                        .minimumNumericCharacters(resultSet.getInt("min_digits"))
                        .minimumSpecialCharacters(resultSet.getInt("min_symbols"))
                        .lowerCaseCharacters(resultSet.getString("lower_case_characters"))
                        .upperCaseCharacters(resultSet.getString("upper_case_characters"))
                        .digitsCharacters(resultSet.getString("digits_characters"))
                        .symbolsCharacters(resultSet.getString("symbols_characters")));
    }

    public PasswordValidatorSettings getPasswordValidatorSettings() {
        return jdbcTemplate.queryForObject(SETTINGS_SELECT,
                (resultSet, _) -> new PasswordValidatorSettings(
                        resultSet.getInt("min_upper_case_letters"),
                        resultSet.getInt("min_lower_case_letters"),
                        resultSet.getInt("min_digits"),
                        resultSet.getInt("min_symbols"),
                        resultSet.getInt("min_password_length"),
                        resultSet.getInt("max_password_length"),
                        resultSet.getString("lower_case_characters"),
                        resultSet.getString("upper_case_characters"),
                        resultSet.getString("digits_characters"),
                        resultSet.getString("symbols_characters")));
    }

    public void updateArgon2Settings(Argon2SettingsDto settings, String updatedBy) {
        int updatedRows = jdbcTemplate.update("UPDATE auth_security_settings SET " +
                        "argon2_type = ?, argon2_version = ?, argon2_iterations = ?, argon2_memory_limit = ?, " +
                        "argon2_parallelism = ?, argon2_salt_length = ?, argon2_hash_length = ?, argon2_character_set = ?, " +
                        "version = version + 1, updated_at = CURRENT_TIMESTAMP, updated_by = ? WHERE id = 1",
                argon2TypeValue(settings), argon2VersionValue(settings), settings.getArgon2Iterations(),
                settings.getArgon2MemoryLimit(), settings.getArgon2Parallelism(), settings.getArgon2SaltLength(),
                settings.getArgon2HashLength(), canonicalCharset(settings.getArgon2CharacterSet()), updatedBy);
        requireSingletonRowUpdated(updatedRows);
    }

    public void savePasswordValidationParameters(PasswordValidatorParametersDto parameters, String updatedBy) {
        int updatedRows = jdbcTemplate.update("UPDATE auth_security_settings SET " +
                        "min_password_length = ?, max_password_length = ?, min_lower_case_letters = ?, " +
                        "min_upper_case_letters = ?, min_digits = ?, min_symbols = ?, " +
                        "lower_case_characters = ?, upper_case_characters = ?, digits_characters = ?, symbols_characters = ?, " +
                        "version = version + 1, updated_at = CURRENT_TIMESTAMP, updated_by = ? WHERE id = 1",
                parameters.getMinimumPasswordLength(), parameters.getMaximumPasswordLength(),
                parameters.getMinimumLowercaseCharacters(), parameters.getMinimumUppercaseCharacters(),
                parameters.getMinimumNumericCharacters(), parameters.getMinimumSpecialCharacters(),
                parameters.getLowerCaseCharacters(), parameters.getUpperCaseCharacters(),
                parameters.getDigitsCharacters(), parameters.getSymbolsCharacters(), updatedBy);
        requireSingletonRowUpdated(updatedRows);
    }

    private static int argon2TypeValue(Argon2SettingsDto settings) {
        return switch (Objects.requireNonNull(settings.getArgon2Type())) {
            case ARGON2D -> 0;
            case ARGON2I -> 1;
            case ARGON2ID -> 2;
        };
    }

    private static int argon2VersionValue(Argon2SettingsDto settings) {
        return switch (Objects.requireNonNull(settings.getArgon2Version())) {
            case V1_0 -> 16;
            case V1_3 -> 19;
        };
    }

    private static String canonicalCharset(String charsetName) {
        if (charsetName == null || charsetName.length() > 64) {
            throw new IllegalArgumentException("Invalid Argon2 character set");
        }
        try {
            return Charset.forName(charsetName).name();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported Argon2 character set: " + charsetName, exception);
        }
    }

    private static void requireSingletonRowUpdated(int updatedRows) {
        if (updatedRows != 1) {
            throw new IllegalStateException("The auth security settings row is missing");
        }
    }
}
