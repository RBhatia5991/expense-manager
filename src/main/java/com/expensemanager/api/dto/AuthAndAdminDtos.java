package com.expensemanager.api.dto;

import com.expensemanager.entity.AppErrorLog;
import com.expensemanager.entity.AppUser;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class AuthAndAdminDtos {

    private AuthAndAdminDtos() {
    }

    public record UserProfileDto(
            Long id,
            AppUser.Role role,
            String displayName,
            String email,
            String phoneNumber,
            AppUser.AuthProvider authProvider,
            AppUser.Platform platform,
            String appVersion,
            Instant createdAt,
            Instant lastSeenAt
    ) {
        public static UserProfileDto from(AppUser u) {
            return new UserProfileDto(
                    u.getId(),
                    u.getRole(),
                    u.getDisplayName(),
                    u.getEmail(),
                    u.getPhoneNumber(),
                    u.getAuthProvider(),
                    u.getPlatform(),
                    u.getAppVersion(),
                    u.getCreatedAt(),
                    u.getLastSeenAt()
            );
        }
    }

    public record AuthResponse(
            String accessToken,
            boolean newUser,
            UserProfileDto user
    ) {
    }

    public record OAuthLoginRequest(
            String idToken,
            String email,
            String displayName,
            AppUser.Platform platform,
            String appVersion,
            String deviceInstallId
    ) {
    }

    public record RequestOtpRequest(
            @NotBlank(message = "phoneNumber is required")
            @Size(min = 8, max = 32)
            String phoneNumber
    ) {
    }

    public record RequestOtpResponse(
            String phoneNumber,
            int expiresInSeconds,
            String devOtp
    ) {
    }

    public record VerifyOtpRequest(
            @NotBlank(message = "phoneNumber is required")
            String phoneNumber,

            @NotBlank(message = "otp is required")
            @Size(min = 4, max = 8)
            String otp,

            String displayName,
            AppUser.Platform platform,
            String appVersion,
            String deviceInstallId
    ) {
    }

    public record InstallPingRequest(
            @NotBlank(message = "deviceInstallId is required")
            @Size(max = 128)
            String deviceInstallId,

            AppUser.Platform platform,
            @Size(max = 32) String appVersion,
            @Size(max = 64) String osVersion
    ) {
    }

    public record ReportErrorRequest(
            AppErrorLog.Platform platform,
            @Size(max = 32) String appVersion,
            @Size(max = 80) String screen,
            AppErrorLog.Severity severity,

            @NotBlank(message = "errorMessage is required")
            @Size(max = 500)
            String errorMessage,

            @Size(max = 8000) String stackTrace
    ) {
    }

    public record PlatformCountsDto(
            long total,
            long ios,
            long android,
            long web,
            long other
    ) {
    }

    public record ProviderCountsDto(
            long apple,
            long google,
            long phone
    ) {
    }

    public record AdminOverviewResponse(
            PlatformCountsDto installs,
            PlatformCountsDto enrolledUsers,
            ProviderCountsDto usersByProvider,
            long unresolvedErrors,
            long totalErrors
    ) {
    }

    public record ErrorLogDto(
            Long id,
            Long userId,
            AppErrorLog.Source source,
            AppErrorLog.Platform platform,
            String appVersion,
            String screen,
            AppErrorLog.Severity severity,
            String errorMessage,
            String stackTrace,
            boolean resolved,
            Instant createdAt
    ) {
        public static ErrorLogDto from(AppErrorLog e) {
            return new ErrorLogDto(
                    e.getId(),
                    e.getUserId(),
                    e.getSource(),
                    e.getPlatform(),
                    e.getAppVersion(),
                    e.getScreen(),
                    e.getSeverity(),
                    e.getErrorMessage(),
                    e.getStackTrace(),
                    e.isResolved(),
                    e.getCreatedAt()
            );
        }
    }

    public record AdminErrorsResponse(
            long unresolvedCount,
            List<ErrorLogDto> errors
    ) {
    }
}
