package eu.oberon.oss.app.aw.auth.controller;

import eu.oberon.oss.app.aw.auth.model.AuthUserProfile;
import eu.oberon.oss.app.aw.auth.service.UserAccountService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth/profile")
public class UserProfileController {

    private final UserAccountService userAccountService;

    public UserProfileController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @GetMapping
    public ResponseEntity<AuthUserProfile> getProfile(@AuthenticationPrincipal Jwt jwt) {
        if (isPasswordChangeRequired(jwt)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        AuthUserProfile profile = userAccountService.getProfile(jwt.getSubject());
        return profile == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(profile);
    }

    @PutMapping
    public ResponseEntity<AuthUserProfile> updateProfile(@AuthenticationPrincipal Jwt jwt,
                                                         @RequestBody ProfileUpdateRequest request) {
        if (isPasswordChangeRequired(jwt)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        AuthUserProfile profile = userAccountService.updateProfile(jwt.getSubject(), request.firstName(),
                request.lastName(), request.email());
        return ResponseEntity.ok(profile);
    }

    private static boolean isPasswordChangeRequired(Jwt jwt) {
        return Boolean.TRUE.equals(jwt.getClaim("password_change_required"));
    }

    public record ProfileUpdateRequest(String firstName, String lastName, String email) {
    }
}