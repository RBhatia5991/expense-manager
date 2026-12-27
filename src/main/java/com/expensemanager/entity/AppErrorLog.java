package com.expensemanager.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "app_error_log")
public class AppErrorLog {

    public enum Source {
        FRONTEND,
        BACKEND
    }

    public enum Platform {
        IOS,
        ANDROID,
        WEB,
        SERVER,
        UNKNOWN
    }

    public enum Severity {
        WARN,
        ERROR,
        FATAL
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 16)
    private Source source;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 16)
    private Platform platform;

    @Column(name = "app_version", length = 32)
    private String appVersion;

    @Column(name = "screen", length = 80)
    private String screen;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 16)
    private Severity severity;

    @Column(name = "error_message", nullable = false, length = 500)
    private String errorMessage;

    @Column(name = "stack_trace", columnDefinition = "TEXT")
    private String stackTrace;

    @Column(name = "resolved", nullable = false)
    private boolean resolved;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AppErrorLog() {
    }

    public AppErrorLog(
            Long userId,
            Source source,
            Platform platform,
            String appVersion,
            String screen,
            Severity severity,
            String errorMessage,
            String stackTrace,
            Instant createdAt
    ) {
        this.userId = userId;
        this.source = source;
        this.platform = platform;
        this.appVersion = appVersion;
        this.screen = screen;
        this.severity = severity;
        this.errorMessage = errorMessage;
        this.stackTrace = stackTrace;
        this.resolved = false;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Source getSource() {
        return source;
    }

    public Platform getPlatform() {
        return platform;
    }

    public String getAppVersion() {
        return appVersion;
    }

    public String getScreen() {
        return screen;
    }

    public Severity getSeverity() {
        return severity;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public boolean isResolved() {
        return resolved;
    }

    public void setResolved(boolean resolved) {
        this.resolved = resolved;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
