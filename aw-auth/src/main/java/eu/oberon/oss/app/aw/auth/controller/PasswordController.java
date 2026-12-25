package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.service.UserAccountService;
import generated.eu.oberon.oss.app.aw.auth.api.PasswordApi;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class PasswordController implements PasswordApi {

    private final UserAccountService userAccountService;

    public PasswordController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @Override
    public ResponseEntity<Void> changePassword(String currentPassword, String newPassword) {
        String username = Objects.requireNonNull(SecurityContextHolder.getContext().getAuthentication()).getName();
        userAccountService.changePassword(username, currentPassword, newPassword);
        return ResponseEntity.ok().build();
    }
}