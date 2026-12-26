package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.service.SettingsService;
import generated.eu.oberon.oss.app.aw.auth.api.SettingsApi;
import generated.eu.oberon.oss.app.aw.auth.model.Argon2SettingsDto;
import generated.eu.oberon.oss.app.aw.auth.model.PasswordValidatorParametersDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
public class SettingsController implements SettingsApi {

    private final SettingsService settingsService;

    @Override
    public ResponseEntity<Argon2SettingsDto> getArgon2Settings() {
        return settingsService.getArgon2Settings();
    }

    @Override
    public ResponseEntity<PasswordValidatorParametersDto> getPasswordValidationParameters() {
        return settingsService.getPasswordValidationParameters();
    }

    @Override
    public ResponseEntity<Void> savePasswordValidationParameters(PasswordValidatorParametersDto passwordValidatorParametersDto) {
        return settingsService.savePasswordValidationParameters(passwordValidatorParametersDto);
    }

    @Override
    public ResponseEntity<Void> updateArgon2Settings(Argon2SettingsDto argon2SettingsDto) {
        return settingsService.updateArgon2Settings(argon2SettingsDto);
    }
}
