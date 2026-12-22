package com.shopsmart.auth;

import com.shopsmart.user.User;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

/** Issues and reads the session JWT, which travels in an HttpOnly cookie. */
@Service
public class TokenService {
    public static final String COOKIE = "SS_TOKEN";
    private static final Duration LIFETIME = Duration.ofHours(8);

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final boolean secureCookie;

    public TokenService(@Value("${app.jwt-secret}") String secret,
                        @Value("${app.cookie-secure}") boolean secureCookie) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 characters");
        }
        if (secureCookie && secret.startsWith("dev-only")) {
            throw new IllegalStateException("Set a real JWT_SECRET in production");
        }
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = NimbusJwtEncoder.withSecretKey(key).build();
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        this.secureCookie = secureCookie;
    }

    public String createToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .claim("ver", user.getTokenVersion())
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public Optional<Jwt> read(String token) {
        try {
            return Optional.of(decoder.decode(token));
        } catch (JwtException e) {
            return Optional.empty();
        }
    }

    public ResponseCookie cookie(User user) {
        return build(createToken(user), LIFETIME);
    }

    public ResponseCookie expiredCookie() {
        return build("", Duration.ZERO);
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(secureCookie).sameSite("Lax").path("/").maxAge(maxAge)
                .build();
    }
}
