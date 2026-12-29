package eu.oberon.oss.app.aw.auth.service;

import eu.oberon.oss.app.aw.auth.repository.AuthUserRepository;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class BootstrapAccountInitializer implements ApplicationRunner {

    private static final String BOOTSTRAP_USERNAME = "aw-admin";
    private static final String USER_ROLE = "user";
    private static final String USER_ROLE_DESCRIPTION = "Standard user";
    private static final String USER_ADMIN_ROLE = "user-admin";
    private static final String USER_ADMIN_ROLE_DESCRIPTION = "Manages users and authentication settings";

    private final AuthUserRepository authUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final String bootstrapPassword;

    public BootstrapAccountInitializer(AuthUserRepository authUserRepository, PasswordEncoder passwordEncoder,
                                       @Value("${auth.bootstrap.password}") String bootstrapPassword) {
        this.authUserRepository = authUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapPassword = bootstrapPassword;
    }

    @Override
    @Transactional
    public void run(@NonNull ApplicationArguments args) {
        if (args.containsOption(ResetAdminPasswordCommand.OPTION_NAME)) {
            return;
        }
        if (bootstrapPassword.isBlank()) {
            throw new IllegalStateException("The bootstrap password must not be blank");
        }
        authUserRepository.ensureRole(USER_ROLE, USER_ROLE_DESCRIPTION);
        authUserRepository.ensureRole(USER_ADMIN_ROLE, USER_ADMIN_ROLE_DESCRIPTION);
        if (!authUserRepository.existsByUsername(BOOTSTRAP_USERNAME)) {
            authUserRepository.createUser(BOOTSTRAP_USERNAME, passwordEncoder.encode(bootstrapPassword),
                    true, true, List.of(USER_ADMIN_ROLE));
        }
    }
}