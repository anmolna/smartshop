package com.shopsmart.auth;

import com.shopsmart.user.Role;
import com.shopsmart.user.User;
import com.shopsmart.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record RegisterRequest(@NotBlank @Size(max = 100) String name,
                                  @NotBlank @Email @Size(max = 254) String email,
                                  @NotBlank @Size(min = 8, max = 72) String password) {}
    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record ForgotRequest(@NotBlank @Email @Size(max = 254) String email) {}
    public record ResetRequest(@NotBlank @Email @Size(max = 254) String email,
                               @NotBlank @Pattern(regexp = "[0-9]{6}") String code,
                               @NotBlank @Size(min = 8, max = 72) String password) {}

    private final PasswordResetService resets;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    private final LoginAttempts attempts;
    private final boolean googleEnabled;

    public AuthController(UserRepository users, PasswordEncoder passwords, TokenService tokens,
                          LoginAttempts attempts, ObjectProvider<ClientRegistrationRepository> google,
                          PasswordResetService resets) {
        this.resets = resets;
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.attempts = attempts;
        this.googleEnabled = google.getIfAvailable() != null;
    }

    @GetMapping("/config")
    Map<String, Boolean> config() {
        return Map.of("googleEnabled", googleEnabled);
    }

    @PostMapping("/register")
    ResponseEntity<CurrentUser> register(@Valid @RequestBody RegisterRequest req) {
        String email = req.email().toLowerCase(Locale.ROOT);
        if (users.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        // The role is fixed here. Never accept it from the request body.
        User user = users.save(new User(email, req.name(), passwords.encode(req.password()), Role.CUSTOMER));
        return signedIn(user);
    }

    @PostMapping("/login")
    ResponseEntity<CurrentUser> login(@Valid @RequestBody LoginRequest req) {
        String email = req.email().toLowerCase(Locale.ROOT);
        if (attempts.isLocked(email)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts, try again later");
        }
        User user = users.findByEmail(email)
                .filter(u -> u.getPasswordHash() != null && passwords.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> {
                    attempts.failed(email);
                    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password");
                });
        attempts.succeeded(email);
        return signedIn(user);
    }

    /** Always answers the same way, so it cannot be used to find out who has an account. */
    @PostMapping("/forgot-password")
    ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotRequest req) {
        resets.sendCode(req.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetRequest req) {
        resets.reset(req.email(), req.code(), req.password());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, tokens.expiredCookie().toString())
                .build();
    }

    @GetMapping("/me")
    CurrentUser me(@AuthenticationPrincipal CurrentUser user) {
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user;
    }

    private ResponseEntity<CurrentUser> signedIn(User u) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, tokens.cookie(u).toString())
                .body(new CurrentUser(u.getId(), u.getEmail(), u.getName(), u.getRole()));
    }
}
