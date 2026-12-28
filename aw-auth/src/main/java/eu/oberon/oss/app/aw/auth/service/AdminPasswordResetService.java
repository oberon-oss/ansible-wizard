package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.PassayPasswordValidator;
import eu.oberon.oss.app.aw.auth.model.AuthUser;
import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.*;

@Service
public class AdminPasswordResetService {

    private static final String ADMIN_USERNAME = "aw-admin";
    private static final int DEFAULT_PASSWORD_LENGTH = 32;

    private final AuthUserRepository authUserRepository;
    private final SettingsRepository settingsRepository;
    private final PassayPasswordValidator passwordValidator;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    public AdminPasswordResetService(AuthUserRepository authUserRepository, SettingsRepository settingsRepository,
                                     PassayPasswordValidator passwordValidator, PasswordEncoder passwordEncoder) {
        this.authUserRepository = authUserRepository;
        this.settingsRepository = settingsRepository;
        this.passwordValidator = passwordValidator;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public String resetPassword() {
        AuthUser admin = authUserRepository.findByUsername(ADMIN_USERNAME)
                .orElseThrow(() -> new IllegalStateException("The aw-admin account does not exist"));
        String password = generatePassword(settingsRepository.getPasswordValidatorSettings());
        passwordValidator.validate(password);
        authUserRepository.updatePassword(admin.id(), passwordEncoder.encode(password), true);
        return password;
    }

    private String generatePassword(SettingsRepository.PasswordValidatorSettings settings) {
        validateLengthPolicy(settings);

        int targetLength = Math.clamp(settings.minPasswordLength(), DEFAULT_PASSWORD_LENGTH,
                settings.maxPasswordLength());
        int[] minimums = minimumCounts(settings);
        int[][] characterGroups = characterGroups(settings);
        int[] allowedCharacters = allowedCharacters(minimums, characterGroups);
        List<Integer> passwordCodePoints = generatePasswordCodePoints(
                targetLength, minimums, characterGroups, allowedCharacters);

        Collections.shuffle(passwordCodePoints, secureRandom);
        StringBuilder password = new StringBuilder();
        passwordCodePoints.forEach(password::appendCodePoint);
        return password.toString();
    }

    private static void validateLengthPolicy(SettingsRepository.PasswordValidatorSettings settings) {
        if (settings.minPasswordLength() < 1 || settings.maxPasswordLength() < settings.minPasswordLength()) {
            throw new IllegalStateException("The configured password length policy is invalid");
        }
    }

    private static int[] minimumCounts(SettingsRepository.PasswordValidatorSettings settings) {
        return new int[]{
                Math.max(0, settings.minLowerCaseLetters()),
                Math.max(0, settings.minUpperCaseLetters()),
                Math.max(0, settings.minDigits()),
                Math.max(0, settings.minSymbols())
        };
    }

    private static int[][] characterGroups(SettingsRepository.PasswordValidatorSettings settings) {
        return new int[][]{
                codePoints(settings.lowerCaseCharacters()),
                codePoints(settings.upperCaseCharacters()),
                codePoints(settings.digitsCharacters()),
                codePoints(settings.symbolsCharacters())
        };
    }

    private static int[] allowedCharacters(int[] minimums, int[][] characterGroups) {
        Set<Integer> allowedCharacters = new LinkedHashSet<>();
        for (int i = 0; i < characterGroups.length; i++) {
            if (minimums[i] > 0 && characterGroups[i].length == 0) {
                throw new IllegalStateException("The configured password character policy cannot be satisfied");
            }
            for (int codePoint : characterGroups[i]) {
                allowedCharacters.add(codePoint);
            }
        }
        if (allowedCharacters.isEmpty()) {
            throw new IllegalStateException("The configured password character policy cannot be satisfied");
        }
        return allowedCharacters.stream().mapToInt(Integer::intValue).toArray();
    }

    private List<Integer> generatePasswordCodePoints(int targetLength, int[] minimums, int[][] characterGroups,
                                                     int[] allowedCharacters) {
        List<Integer> passwordCodePoints = new ArrayList<>(targetLength);
        int[] counts = new int[characterGroups.length];
        for (int position = 0; position < targetLength; position++) {
            int selected = selectCharacter(minimums, characterGroups, counts, allowedCharacters);
            passwordCodePoints.add(selected);
            incrementCounts(characterGroups, counts, selected);
        }
        return passwordCodePoints;
    }

    private int selectCharacter(int[] minimums, int[][] characterGroups, int[] counts, int[] allowedCharacters) {
        List<Integer> bestCandidates = new ArrayList<>();
        int bestCoverage = 0;
        for (int candidate : allowedCharacters) {
            int coverage = characterCoverage(candidate, minimums, characterGroups, counts);
            if (coverage > bestCoverage) {
                bestCoverage = coverage;
                bestCandidates.clear();
            }
            if (coverage == bestCoverage) {
                bestCandidates.add(candidate);
            }
        }
        return bestCandidates.get(secureRandom.nextInt(bestCandidates.size()));
    }

    private static int characterCoverage(int candidate, int[] minimums, int[][] characterGroups, int[] counts) {
        int coverage = 0;
        for (int group = 0; group < characterGroups.length; group++) {
            if (counts[group] < minimums[group] && contains(characterGroups[group], candidate)) {
                coverage++;
            }
        }
        return coverage;
    }

    private static void incrementCounts(int[][] characterGroups, int[] counts, int selected) {
        for (int group = 0; group < characterGroups.length; group++) {
            if (contains(characterGroups[group], selected)) {
                counts[group]++;
            }
        }
    }

    private static int[] codePoints(String characters) {
        return characters.codePoints().distinct().toArray();
    }

    private static boolean contains(int[] characters, int candidate) {
        for (int character : characters) {
            if (character == candidate) {
                return true;
            }
        }
        return false;
    }
}