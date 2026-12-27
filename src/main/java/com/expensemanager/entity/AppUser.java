package com.expensemanager.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "app_user",
        uniqueConstraints = @UniqueConstraint(name = "uq_user_provider_subject", columnNames = {"auth_provider", "provider_subject"})
)
public class AppUser {

    public enum Role {
        ADMIN,
        USER
    }

    public enum AuthProvider {
        APPLE,
        GOOGLE,
        PHONE
    }

    public enum Platform {
        IOS,
        ANDROID,
        WEB,
        UNKNOWN
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    private Role role;

    @Column(name = "display_name", length = 120)
    private String displayName;

    @Column(name = "email", length = 190)
    private String email;

    @Column(name = "phone_number", length = 32)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", nullable = false, length = 16)
    private AuthProvider authProvider;

    @Column(name = "provider_subject", nullable = false, length = 190)
    private String providerSubject;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 16)
    private Platform platform;

    @Column(name = "app_version", length = 32)
    private String appVersion;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    protected AppUser() {
    }

    public AppUser(
            Role role,
            String displayName,
            String email,
            String phoneNumber,
            AuthProvider authProvider,
            String providerSubject,
            Platform platform,
            String appVersion,
            Instant now
    ) {
        this.role = role;
        this.displayName = displayName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.authProvider = authProvider;
        this.providerSubject = providerSubject;
        this.platform = platform;
        this.appVersion = appVersion;
        this.createdAt = now;
        this.lastSeenAt = now;
    }

    public Long getId() {
        return id;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public AuthProvider getAuthProvider() {
        return authProvider;
    }

    public String getProviderSubject() {
        return providerSubject;
    }

    public Platform getPlatform() {
        return platform;
    }

    public void setPlatform(Platform platform) {
        this.platform = platform;
    }

    public String getAppVersion() {
        return appVersion;
    }

    public void setAppVersion(String appVersion) {
        this.appVersion = appVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }
}
