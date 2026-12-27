package com.expensemanager.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "app_install")
public class AppInstall {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_install_id", nullable = false, unique = true, length = 128)
    private String deviceInstallId;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 16)
    private AppUser.Platform platform;

    @Column(name = "app_version", length = 32)
    private String appVersion;

    @Column(name = "os_version", length = 64)
    private String osVersion;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "first_seen_at", nullable = false)
    private Instant firstSeenAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    protected AppInstall() {
    }

    public AppInstall(
            String deviceInstallId,
            AppUser.Platform platform,
            String appVersion,
            String osVersion,
            Long userId,
            Instant now
    ) {
        this.deviceInstallId = deviceInstallId;
        this.platform = platform;
        this.appVersion = appVersion;
        this.osVersion = osVersion;
        this.userId = userId;
        this.firstSeenAt = now;
        this.lastSeenAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getDeviceInstallId() {
        return deviceInstallId;
    }

    public AppUser.Platform getPlatform() {
        return platform;
    }

    public void setPlatform(AppUser.Platform platform) {
        this.platform = platform;
    }

    public String getAppVersion() {
        return appVersion;
    }

    public void setAppVersion(String appVersion) {
        this.appVersion = appVersion;
    }

    public String getOsVersion() {
        return osVersion;
    }

    public void setOsVersion(String osVersion) {
        this.osVersion = osVersion;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Instant getFirstSeenAt() {
        return firstSeenAt;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }

    public void setLastSeenAt(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }
}
