package com.shopsmart.user;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String email;
    private String name;
    private String passwordHash;
    private String googleSub;
    @Enumerated(EnumType.STRING)
    private Role role;
    private int tokenVersion;
    private Instant createdAt = Instant.now();

    protected User() {}

    public User(String email, String name, String passwordHash, Role role) {
        this.email = email;
        this.name = name;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    /** Google has proved ownership of the email, so an unverified password on this account is removed. */
    public void linkGoogle(String sub) {
        if (googleSub == null) {
            googleSub = sub;
            passwordHash = null;
            tokenVersion++; // invalidates every session issued before linking
        }
    }

    /** Changing the password signs out every existing session. */
    public void resetPassword(String newHash) {
        passwordHash = newHash;
        tokenVersion++;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getName() { return name; }
    public String getPasswordHash() { return passwordHash; }
    public String getGoogleSub() { return googleSub; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public int getTokenVersion() { return tokenVersion; }
}
