package eu.oberon.oss.app.aw.auth.config;

import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Getter
public class PasswordValidatorParameters {
    private final int minUpperCaseLetters;
    private final int minLowerCaseLetters;
    private final int minDigits;
    private final int minSymbols;
    private final int minPasswordLength;
    private final int maxPasswordLength;


    private final String lowerCaseCharacters;
    private final String upperCaseCharacters;
    private final String digitsCharacters;
    private final String symbolsCharacters;

    @Autowired
    public PasswordValidatorParameters(SettingsRepository settingsRepository) {
        this(settingsRepository.getPasswordValidatorSettings());
    }

    private PasswordValidatorParameters(SettingsRepository.PasswordValidatorSettings settings) {
        this(settings.minUpperCaseLetters(),
                settings.minLowerCaseLetters(),
                settings.minDigits(),
                settings.minSymbols(),
                settings.minPasswordLength(),
                settings.maxPasswordLength(),
                settings.lowerCaseCharacters(),
                settings.upperCaseCharacters(),
                settings.digitsCharacters(),
                settings.symbolsCharacters());
    }

    public PasswordValidatorParameters(int minUpperCaseLetters,
                                       int minLowerCaseLetters,
                                       int minDigits,
                                       int minSymbols,
                                       int minPasswordLength,
                                       int maxPasswordLength,
                                       String lowerCaseCharacters,
                                       String upperCaseCharacters,
                                       String digitsCharacters,
                                       String symbolsCharacters) {
        this.minUpperCaseLetters = minUpperCaseLetters;
        this.minLowerCaseLetters = minLowerCaseLetters;
        this.minDigits = minDigits;
        this.minSymbols = minSymbols;
        this.minPasswordLength = minPasswordLength;
        this.maxPasswordLength = maxPasswordLength;
        this.lowerCaseCharacters = lowerCaseCharacters;
        this.upperCaseCharacters = upperCaseCharacters;
        this.digitsCharacters = digitsCharacters;
        this.symbolsCharacters = symbolsCharacters;

        LOGGER.debug("""
                        
                        ----- Password validator settings -----
                        minUpperCaseLetters : {}
                        minLowerCaseLetters : {}
                        minDigits           : {}
                        minSymbols          : {}
                        minPasswordLength   : {}
                        maxPasswordLength   : {}
                        
                        lowerCaseCharacters : {}
                        upperCaseCharacters : {}
                        digitsCharacters    : {}
                        symbolsCharacters   : {}
                        ---------------------------------------
                        """,
                minUpperCaseLetters,
                minLowerCaseLetters,
                minDigits,
                minSymbols,
                minPasswordLength,
                maxPasswordLength,
                lowerCaseCharacters,
                upperCaseCharacters,
                digitsCharacters,
                symbolsCharacters
        );
    }
}

