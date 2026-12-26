package eu.oberon.oss.app.aw.auth;

import eu.oberon.oss.app.aw.auth.config.PasswordValidatorParameters;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@Component
public class PassayPasswordValidator {

    private final PasswordValidatorParameters parameters;

}
