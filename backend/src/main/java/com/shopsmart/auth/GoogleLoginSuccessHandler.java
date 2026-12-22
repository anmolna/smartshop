package com.shopsmart.auth;

import com.shopsmart.user.Role;
import com.shopsmart.user.User;
import com.shopsmart.user.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** Turns a successful Google sign-in into the same JWT cookie that password login uses. */
@Component
public class GoogleLoginSuccessHandler implements AuthenticationSuccessHandler {
    private final UserRepository users;
    private final TokenService tokens;

    public GoogleLoginSuccessHandler(UserRepository users, TokenService tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        OidcUser google = (OidcUser) authentication.getPrincipal();
        if (!Boolean.TRUE.equals(google.getEmailVerified())) {
            response.sendRedirect("/login?error=unverified");
            return;
        }
        String email = google.getEmail().toLowerCase(Locale.ROOT);
        String name = google.getFullName() != null ? google.getFullName() : email;

        User user = users.findByGoogleSub(google.getSubject())
                .or(() -> users.findByEmail(email))
                .orElseGet(() -> new User(email, name, null, Role.CUSTOMER));
        user.linkGoogle(google.getSubject());
        user = users.save(user);

        var session = request.getSession(false);
        if (session != null) session.invalidate();
        response.addHeader(HttpHeaders.SET_COOKIE, tokens.cookie(user).toString());
        response.sendRedirect("/");
    }
}
