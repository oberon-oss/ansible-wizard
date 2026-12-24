package eu.oberon.oss.app.aw.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class AuthenticationService {

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final String issuer;
    private final String audience;
    private final Duration tokenLifetime;

    public AuthenticationService(AuthenticationManager authenticationManager, JwtEncoder jwtEncoder, Clock clock,
                                 @Value("${auth.jwt.issuer}") String issuer,
                                 @Value("${auth.jwt.audience}") String audience,
                                 @Value("${auth.jwt.lifetime-seconds}") long lifetimeSeconds) {
        if (issuer.isBlank() || audience.isBlank()) {
            throw new IllegalArgumentException("JWT issuer and audience must not be blank");
        }
        if (lifetimeSeconds <= 0) {
            throw new IllegalArgumentException("JWT lifetime must be greater than zero");
        }
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.issuer = issuer;
        this.audience = audience;
        this.tokenLifetime = Duration.ofSeconds(lifetimeSeconds);
    }

    public TokenResponse authenticate(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new BadCredentialsException("Invalid username or password");
        }

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password));
        Instant issuedAt = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(tokenLifetime);

        boolean passwordChangeRequired = authentication.getPrincipal() instanceof AuthUserDetails userDetails && userDetails.mustChangePassword();

        List<String> roles = passwordChangeRequired ? List.of() : authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .distinct()
                .toList();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(authentication.getName())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("roles", roles)
                .claim("password_change_required", passwordChangeRequired)
                .build();

        String encodedToken = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
        return new TokenResponse(encodedToken, "Bearer", tokenLifetime.toSeconds(), passwordChangeRequired);
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, boolean passwordChangeRequired) {
    }
}