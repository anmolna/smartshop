package com.shopsmart.auth;

import com.shopsmart.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Not a bean on purpose, so Spring Boot does not register it a second time as a servlet filter.
 * The user is loaded on each request so role changes and revoked sessions apply at once.
 */
public class CookieJwtFilter extends OncePerRequestFilter {
    private final TokenService tokens;
    private final UserRepository users;

    public CookieJwtFilter(TokenService tokens, UserRepository users) {
        this.tokens = tokens;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            Arrays.stream(cookies)
                    .filter(c -> c.getName().equals(TokenService.COOKIE))
                    .findFirst()
                    .flatMap(c -> tokens.read(c.getValue()))
                    .ifPresent(jwt -> users.findById(Long.valueOf(jwt.getSubject()))
                            .filter(u -> ((Number) jwt.getClaim("ver")).intValue() == u.getTokenVersion())
                            .ifPresent(u -> {
                                var principal = new CurrentUser(u.getId(), u.getEmail(), u.getName(), u.getRole());
                                var auth = new UsernamePasswordAuthenticationToken(principal, null,
                                        List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole())));
                                SecurityContext context = SecurityContextHolder.createEmptyContext();
                                context.setAuthentication(auth);
                                SecurityContextHolder.setContext(context);
                            }));
        }
        chain.doFilter(request, response);
    }
}
