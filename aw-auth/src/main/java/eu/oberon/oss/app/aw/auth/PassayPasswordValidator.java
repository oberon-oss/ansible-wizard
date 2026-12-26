package eu.oberon.oss.app.aw.auth;

import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import org.passay.PasswordData;
import org.passay.PasswordValidator;
import org.passay.Rule;
import org.passay.RuleResult;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class PassayPasswordValidator {

    private final SettingsRepository settingsRepository;

    public PassayPasswordValidator(SettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    public void validate(String password) {
        if (password == null) {
            throw invalidPassword();
        }

        SettingsRepository.PasswordValidatorSettings settings = settingsRepository.getPasswordValidatorSettings();
        Rule policyRule = new PasswordPolicyRule(settings);
        boolean valid = new PasswordValidator(List.of(policyRule)).validate(new PasswordData(password)).isValid();
        if (!valid) {
            throw invalidPassword();
        }
    }

    private static ResponseStatusException invalidPassword() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Password does not meet the configured password policy");
    }

    private static final class PasswordPolicyRule implements Rule {

        private final SettingsRepository.PasswordValidatorSettings settings;

        private PasswordPolicyRule(SettingsRepository.PasswordValidatorSettings settings) {
            this.settings = settings;
        }

        @Override
        public RuleResult validate(PasswordData passwordData) {
            String password = passwordData.getPassword();
            if (password == null) {
                return new RuleResult(false);
            }

            int[] passwordCodePoints = password.codePoints().toArray();
            if (passwordCodePoints.length < settings.minPasswordLength()
                    || passwordCodePoints.length > settings.maxPasswordLength()) {
                return new RuleResult(false);
            }

            Set<Integer> lowercase = codePointSet(settings.lowerCaseCharacters());
            Set<Integer> uppercase = codePointSet(settings.upperCaseCharacters());
            Set<Integer> digits = codePointSet(settings.digitsCharacters());
            Set<Integer> symbols = codePointSet(settings.symbolsCharacters());
            Set<Integer> allowed = new HashSet<>();
            allowed.addAll(lowercase);
            allowed.addAll(uppercase);
            allowed.addAll(digits);
            allowed.addAll(symbols);

            if (Arrays.stream(passwordCodePoints).anyMatch(codePoint -> !allowed.contains(codePoint))) {
                return new RuleResult(false);
            }

            long lowercaseCount = count(passwordCodePoints, lowercase);
            long uppercaseCount = count(passwordCodePoints, uppercase);
            long digitCount = count(passwordCodePoints, digits);
            long symbolCount = count(passwordCodePoints, symbols);
            return new RuleResult(lowercaseCount >= settings.minLowerCaseLetters()
                    && uppercaseCount >= settings.minUpperCaseLetters()
                    && digitCount >= settings.minDigits()
                    && symbolCount >= settings.minSymbols());
        }

        private static Set<Integer> codePointSet(String characters) {
            return characters.codePoints().boxed().collect(java.util.stream.Collectors.toSet());
        }

        private static long count(int[] codePoints, Set<Integer> characters) {
            return Arrays.stream(codePoints).filter(characters::contains).count();
        }
    }
}
