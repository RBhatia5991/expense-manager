package com.expensemanager.service;

import com.expensemanager.api.dto.AuthAndAdminDtos.*;
import com.expensemanager.entity.AppErrorLog;
import com.expensemanager.entity.AppInstall;
import com.expensemanager.entity.AppUser;
import com.expensemanager.repository.AppErrorLogRepository;
import com.expensemanager.repository.AppInstallRepository;
import com.expensemanager.repository.AppUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class TelemetryAndAdminService {

    private final AppInstallRepository installRepo;
    private final AppUserRepository userRepo;
    private final AppErrorLogRepository errorRepo;
    private final Clock clock;

    public TelemetryAndAdminService(
            AppInstallRepository installRepo,
            AppUserRepository userRepo,
            AppErrorLogRepository errorRepo,
            Clock clock
    ) {
        this.installRepo = installRepo;
        this.userRepo = userRepo;
        this.errorRepo = errorRepo;
        this.clock = clock;
    }

    @Transactional
    public void recordInstallPing(InstallPingRequest req, Long authenticatedUserId) {
        Instant now = clock.instant();
        AppUser.Platform platform = req.platform() != null ? req.platform() : AppUser.Platform.UNKNOWN;

        AppInstall install = installRepo.findByDeviceInstallId(req.deviceInstallId().trim())
                .orElseGet(() -> new AppInstall(
                        req.deviceInstallId().trim(),
                        platform,
                        req.appVersion(),
                        req.osVersion(),
                        authenticatedUserId,
                        now
                ));

        install.setPlatform(platform);
        if (req.appVersion() != null && !req.appVersion().isBlank()) {
            install.setAppVersion(req.appVersion());
        }
        if (req.osVersion() != null && !req.osVersion().isBlank()) {
            install.setOsVersion(req.osVersion());
        }
        if (authenticatedUserId != null) {
            install.setUserId(authenticatedUserId);
        }
        install.setLastSeenAt(now);
        installRepo.save(install);
    }

    @Transactional
    public ErrorLogDto recordClientError(ReportErrorRequest req, Long authenticatedUserId) {
        Instant now = clock.instant();
        AppErrorLog saved = errorRepo.save(new AppErrorLog(
                authenticatedUserId,
                AppErrorLog.Source.FRONTEND,
                req.platform() != null ? req.platform() : AppErrorLog.Platform.UNKNOWN,
                req.appVersion(),
                req.screen(),
                req.severity() != null ? req.severity() : AppErrorLog.Severity.ERROR,
                truncate(req.errorMessage(), 500),
                truncate(req.stackTrace(), 8000),
                now
        ));
        return ErrorLogDto.from(saved);
    }

    @Transactional
    public void recordBackendError(Long userId, String endpoint, Throwable ex) {
        Instant now = clock.instant();
        StringBuilder stack = new StringBuilder();
        for (StackTraceElement el : ex.getStackTrace()) {
            if (stack.length() > 3500) break;
            stack.append(el).append('\n');
        }
        errorRepo.save(new AppErrorLog(
                userId,
                AppErrorLog.Source.BACKEND,
                AppErrorLog.Platform.SERVER,
                null,
                truncate(endpoint, 80),
                AppErrorLog.Severity.ERROR,
                truncate(ex.getClass().getSimpleName() + ": " + ex.getMessage(), 500),
                stack.toString(),
                now
        ));
    }

    @Transactional(readOnly = true)
    public AdminOverviewResponse getAdminOverview() {
        long installsTotal = installRepo.count();
        long installsIos = installRepo.countByPlatform(AppUser.Platform.IOS);
        long installsAndroid = installRepo.countByPlatform(AppUser.Platform.ANDROID);
        long installsWeb = installRepo.countByPlatform(AppUser.Platform.WEB);
        long installsOther = Math.max(0, installsTotal - installsIos - installsAndroid - installsWeb);

        long usersTotal = userRepo.count();
        long usersIos = userRepo.countByPlatform(AppUser.Platform.IOS);
        long usersAndroid = userRepo.countByPlatform(AppUser.Platform.ANDROID);
        long usersWeb = userRepo.countByPlatform(AppUser.Platform.WEB);
        long usersOther = Math.max(0, usersTotal - usersIos - usersAndroid - usersWeb);

        long appleUsers = userRepo.countByAuthProvider(AppUser.AuthProvider.APPLE);
        long googleUsers = userRepo.countByAuthProvider(AppUser.AuthProvider.GOOGLE);
        long phoneUsers = userRepo.countByAuthProvider(AppUser.AuthProvider.PHONE);

        long unresolvedErrors = errorRepo.countByResolvedFalse();
        long totalErrors = errorRepo.count();

        return new AdminOverviewResponse(
                new PlatformCountsDto(installsTotal, installsIos, installsAndroid, installsWeb, installsOther),
                new PlatformCountsDto(usersTotal, usersIos, usersAndroid, usersWeb, usersOther),
                new ProviderCountsDto(appleUsers, googleUsers, phoneUsers),
                unresolvedErrors,
                totalErrors
        );
    }

    @Transactional(readOnly = true)
    public List<UserProfileDto> listRecentUsers() {
        return userRepo.findTop100ByOrderByCreatedAtDesc()
                .stream()
                .map(UserProfileDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminErrorsResponse listErrors(boolean unresolvedOnly) {
        List<ErrorLogDto> errors = (unresolvedOnly
                ? errorRepo.findTop100ByResolvedFalseOrderByCreatedAtDesc()
                : errorRepo.findTop100ByOrderByCreatedAtDesc())
                .stream()
                .map(ErrorLogDto::from)
                .toList();
        return new AdminErrorsResponse(errorRepo.countByResolvedFalse(), errors);
    }

    @Transactional
    public ErrorLogDto resolveError(Long errorId) {
        AppErrorLog log = errorRepo.findById(errorId)
                .orElseThrow(() -> new IllegalArgumentException("Error log not found: " + errorId));
        log.setResolved(true);
        return ErrorLogDto.from(errorRepo.save(log));
    }

    private String truncate(String val, int max) {
        if (val == null) return null;
        return val.length() <= max ? val : val.substring(0, max);
    }
}
