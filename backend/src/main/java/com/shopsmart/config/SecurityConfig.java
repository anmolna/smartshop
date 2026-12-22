package com.shopsmart.config;

import com.shopsmart.auth.CookieJwtFilter;
import com.shopsmart.auth.GoogleLoginSuccessHandler;
import com.shopsmart.auth.TokenService;
import com.shopsmart.user.UserRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http, TokenService tokens, UserRepository users,
                                 GoogleLoginSuccessHandler googleSuccess,
                                 ObjectProvider<ClientRegistrationRepository> google) throws Exception {
        http
            // Cookies are sent automatically by the browser, so CSRF protection stays on.
            .csrf(csrf -> csrf.spa())
            // Identity comes only from the JWT cookie, never from a server session.
            .securityContext(sc -> sc.securityContextRepository(new RequestAttributeSecurityContextRepository()))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/auth/**").permitAll()
                // The admin runs the shop and cannot buy from it.
                .requestMatchers("/api/cart/**", "/api/orders/**", "/api/payments/**").hasAnyRole("CUSTOMER", "AGENT")
                .requestMatchers("/api/**").authenticated()
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/actuator/**").denyAll()
                .anyRequest().permitAll())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .logout(l -> l.disable())
            .addFilterBefore(new CookieJwtFilter(tokens, users), UsernamePasswordAuthenticationFilter.class);

        if (google.getIfAvailable() != null) {
            http.oauth2Login(o -> o.loginPage("/login").successHandler(googleSuccess));
        }
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
