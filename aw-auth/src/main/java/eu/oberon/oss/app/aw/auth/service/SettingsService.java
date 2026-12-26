package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.repository.SettingsRepository;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import generated.eu.oberon.oss.app.aw.auth.model.PasswordValidatorParametersDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class SettingsService {

    private final SettingsRepository settingsRepository;
    private final PasswordValidatorSettingsValidator passwordValidatorSettingsValidator;

    public SettingsService(SettingsRepository settingsRepository,
                           PasswordValidatorSettingsValidator passwordValidatorSettingsValidator) {
        this.settingsRepository = settingsRepository;
        this.passwordValidatorSettingsValidator = passwordValidatorSettingsValidator;
    }

    public ResponseEntity<Argon2SettingsDto> getArgon2Settings() {
        return ResponseEntity.ok(settingsRepository.getArgon2Settings());
    }

    public ResponseEntity<PasswordValidatorParametersDto> getPasswordValidationParameters() {
        return ResponseEntity.ok(settingsRepository.getPasswordValidationParameters());
    }

    public ResponseEntity<Void> savePasswordValidationParameters(PasswordValidatorParametersDto passwordValidatorParametersDto) {
        passwordValidatorSettingsValidator.validate(passwordValidatorParametersDto);
        settingsRepository.savePasswordValidationParameters(passwordValidatorParametersDto, currentUsername());
        return ResponseEntity.noContent().build();
    }

    public ResponseEntity<Void> updateArgon2Settings(Argon2SettingsDto argon2SettingsDto) {
        settingsRepository.updateArgon2Settings(argon2SettingsDto, currentUsername());
        return ResponseEntity.noContent().build();
    }

    private static String currentUsername() {
        return Objects.requireNonNull(SecurityContextHolder.getContext().getAuthentication()).getName();
    }
}
