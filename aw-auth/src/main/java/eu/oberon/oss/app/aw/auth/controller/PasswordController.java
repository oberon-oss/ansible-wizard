package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.service.AuthenticationService;
import eu.oberon.oss.app.aw.auth.service.UserAccountService;
import generated.eu.oberon.oss.app.aw.auth.api.PasswordApi;
import generated.eu.oberon.oss.app.aw.auth.model.TokenResponseDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class PasswordController implements PasswordApi {

    private final UserAccountService userAccountService;
    private final AuthenticationService authenticationService;

    public PasswordController(UserAccountService userAccountService, AuthenticationService authenticationService) {
        this.userAccountService = userAccountService;
        this.authenticationService = authenticationService;
    }

    @Override
    public ResponseEntity<TokenResponseDto> changePassword(String currentPassword, String newPassword) {
        String username = Objects.requireNonNull(SecurityContextHolder.getContext().getAuthentication()).getName();
        userAccountService.changePassword(username, currentPassword, newPassword);
        AuthenticationService.TokenResponse token = authenticationService.authenticate(username, newPassword);
        return ResponseEntity.ok(new TokenResponseDto()
                .accessToken(token.accessToken())
                .tokenType(TokenResponseDto.TokenTypeEnum.BEARER)
                .expiresIn(token.expiresIn())
                .passwordChangeRequired(token.passwordChangeRequired()));
    }
}