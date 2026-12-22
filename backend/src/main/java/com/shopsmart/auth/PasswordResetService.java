package com.shopsmart.auth;

import com.shopsmart.user.User;
import com.shopsmart.user.UserRepository;
import java.security.SecureRandom;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PasswordResetService {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final LoginAttempts attempts;
    private final JdbcClient db;
    private final JavaMailSender mail;
    private final String from;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserRepository users, PasswordEncoder passwords, LoginAttempts attempts,
                                JdbcClient db, JavaMailSender mail,
                                @Value("${spring.mail.username}") String from) {
        this.users = users;
        this.passwords = passwords;
        this.attempts = attempts;
        this.db = db;
        this.mail = mail;
        this.from = from;
    }

    /** Runs in the background, so the response time does not reveal whether the email is registered. */
    @Async
    public void sendCode(String email) {
        if (from.isBlank()) {
            log.warn("Password reset requested, but MAIL_USERNAME is not set, so no email was sent");
            return;
        }
        User user = users.findByEmail(email.toLowerCase(Locale.ROOT)).orElse(null);
        if (user == null) return;
        // At most one code a minute and five an hour, so codes cannot be guessed by asking again and again.
        boolean tooMany = db.sql("""
                SELECT count(*) FILTER (WHERE created_at > now() - interval '1 minute') > 0
                    OR count(*) >= 5
                FROM password_reset_codes
                WHERE user_id = ? AND created_at > now() - interval '1 hour'""")
                .param(user.getId()).query(Boolean.class).single();
        if (tooMany) return;

        String code = "%06d".formatted(random.nextInt(1_000_000));
        db.sql("UPDATE password_reset_codes SET expires_at = now() WHERE user_id = ? AND expires_at > now()")
                .param(user.getId()).update();
        db.sql("""
                INSERT INTO password_reset_codes (user_id, code_hash, expires_at)
                VALUES (?, ?, now() + interval '10 minutes')""")
                .params(user.getId(), passwords.encode(code)).update();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail()); // the person who forgot the password, not the sender
        message.setSubject("Your ShopSmart OTP");
        message.setText("Your OTP to reset your password is " + code
                + "\n\nIt is valid for 10 minutes. If you did not ask for it, ignore this email.");
        try {
            mail.send(message);
        } catch (RuntimeException e) {
            db.sql("DELETE FROM password_reset_codes WHERE user_id = ?").param(user.getId()).update();
            log.error("Could not send the password reset email: {}", e.getMessage());
        }
    }

    private record Code(long id, String codeHash) {}

    // No surrounding transaction: a wrong guess must stay counted even though the request fails.
    public void reset(String email, String code, String newPassword) {
        ResponseStatusException invalid = new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Wrong or expired OTP. After 5 wrong tries, request a new one.");
        User user = users.findByEmail(email.toLowerCase(Locale.ROOT)).orElseThrow(() -> invalid);
        Code active = db.sql("""
                UPDATE password_reset_codes SET attempts = attempts + 1
                WHERE user_id = ? AND expires_at > now() AND attempts < 5
                RETURNING id, code_hash""")
                .param(user.getId())
                .query((rs, n) -> new Code(rs.getLong("id"), rs.getString("code_hash")))
                .optional()
                .orElseThrow(() -> invalid);
        if (!passwords.matches(code, active.codeHash())) throw invalid;
        // Only one request can use up the code.
        int used = db.sql("UPDATE password_reset_codes SET expires_at = now() WHERE id = ? AND expires_at > now()")
                .param(active.id()).update();
        if (used != 1) throw invalid;
        user.resetPassword(passwords.encode(newPassword));
        users.save(user);
        attempts.succeeded(user.getEmail());
    }
}
