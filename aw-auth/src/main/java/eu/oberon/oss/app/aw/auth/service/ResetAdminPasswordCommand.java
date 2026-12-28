package eu.oberon.oss.app.aw.auth.service;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class ResetAdminPasswordCommand implements ApplicationRunner {

    public static final String OPTION_NAME = "reset-aw-admin-password";

    private final AdminPasswordResetService adminPasswordResetService;

    public ResetAdminPasswordCommand(AdminPasswordResetService adminPasswordResetService) {
        this.adminPasswordResetService = adminPasswordResetService;
    }

    @Override
    public void run(@NonNull ApplicationArguments args) {
        if (args.containsOption(OPTION_NAME)) {
            String password = adminPasswordResetService.resetPassword();
            LOGGER.info("Temporary password for aw-admin: {}", password);
        }
    }
}