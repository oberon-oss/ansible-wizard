package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.service.AuthenticationService;
import generated.eu.oberon.oss.app.aw.auth.api.AuthenticationApi;
import generated.eu.oberon.oss.app.aw.auth.model.LoginRequestDto;
import generated.eu.oberon.oss.app.aw.auth.model.TokenResponseDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController implements AuthenticationApi {

    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @Override
    public ResponseEntity<TokenResponseDto> login(LoginRequestDto request) {
        AuthenticationService.TokenResponse token = authenticationService.authenticate(
                request.getUsername(), request.getPassword());
        return ResponseEntity.ok(new TokenResponseDto()
                .accessToken(token.accessToken())
                .tokenType(TokenResponseDto.TokenTypeEnum.BEARER)
                .expiresIn(token.expiresIn())
                .passwordChangeRequired(token.passwordChangeRequired()));
    }
}