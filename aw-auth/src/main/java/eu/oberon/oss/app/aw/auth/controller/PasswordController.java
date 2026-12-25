package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.service.UserAccountService;
import generated.eu.oberon.oss.app.aw.auth.api.PasswordApi;
import generated.eu.oberon.oss.app.aw.auth.model.ChangePasswordRequestDto;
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
    public ResponseEntity<Void> changePassword(ChangePasswordRequestDto request) {
        String username = Objects.requireNonNull(SecurityContextHolder.getContext().getAuthentication()).getName();
        userAccountService.changePassword(username, request.getCurrentPassword(), request.getNewPassword());
        return ResponseEntity.ok().build();
    }
}