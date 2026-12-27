package com.expensemanager.service;

import com.expensemanager.api.dto.AuthAndAdminDtos.*;
import com.expensemanager.entity.AppUser;
import com.expensemanager.entity.PhoneOtp;
import com.expensemanager.repository.AppInstallRepository;
import com.expensemanager.repository.AppUserRepository;
import com.expensemanager.repository.PhoneOtpRepository;
import com.expensemanager.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository userRepo;
    private final PhoneOtpRepository otpRepo;
    private final AppInstallRepository installRepo;
    private final OAuthTokenVerifier oauthVerifier;
    private final JwtService jwtService;
    private final Clock clock;
    private final String jwtSecret;
    private final String adminEmail;
    private final String adminPhone;
    private final boolean devMode;

    public AuthService(
            AppUserRepository userRepo,
            PhoneOtpRepository otpRepo,
            AppInstallRepository installRepo,
            OAuthTokenVerifier oauthVerifier,
            JwtService jwtService,
            Clock clock,
            @Value("${app.auth.jwt-secret}") String jwtSecret,
            @Value("${app.auth.admin-email:}") String adminEmail,
            @Value("${app.auth.admin-phone:}") String adminPhone,
            @Value("${app.auth.dev-mode:false}") boolean devMode
    ) {
        this.userRepo = userRepo;
        this.otpRepo = otpRepo;
        this.installRepo = installRepo;
        this.oauthVerifier = oauthVerifier;
        this.jwtService = jwtService;
        this.clock = clock;
        this.jwtSecret = jwtSecret;
        this.adminEmail = adminEmail == null ? "" : adminEmail.trim().toLowerCase(Locale.ROOT);
        this.adminPhone = normalizePhone(adminPhone);
        this.devMode = devMode;
    }

    @Transactional
    public AuthResponse loginWithGoogle(OAuthLoginRequest req) {
        OAuthTokenVerifier.VerifiedIdentity id = oauthVerifier.verifyGoogle(req.idToken(), req.email(), req.displayName());
        return upsertOAuthUser(
                AppUser.AuthProvider.GOOGLE,
                id.subject(),
                id.email(),
                id.displayName(),
                req.platform(),
                req.appVersion(),
                req.deviceInstallId()
        );
    }

    @Transactional
    public AuthResponse loginWithApple(OAuthLoginRequest req) {
        OAuthTokenVerifier.VerifiedIdentity id = oauthVerifier.verifyApple(req.idToken(), req.email(), req.displayName());
        return upsertOAuthUser(
                AppUser.AuthProvider.APPLE,
                id.subject(),
                id.email(),
                id.displayName(),
                req.platform(),
                req.appVersion(),
                req.deviceInstallId()
        );
    }

    @Transactional
    public RequestOtpResponse requestPhoneOtp(RequestOtpRequest req) {
        String phone = normalizePhone(req.phoneNumber());
        if (phone.length() < 10) {
            throw new IllegalArgumentException("Enter a valid phone number (with country code, e.g. +919876543210)");
        }

        Instant now = clock.instant();
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        String otpHash = hashOtp(phone, code);
        otpRepo.save(new PhoneOtp(phone, otpHash, now.plus(OTP_TTL), now));

        if (devMode) {
            log.info("[DEV MODE] Phone OTP for {} is: {}", phone, code);
        } else {
            // Plug in real SMS OTP provider (Firebase Phone Auth / MSG91 / Twilio) here for production.
            log.info("OTP generated for phone ending {}", phone.substring(Math.max(0, phone.length() - 4)));
        }

        return new RequestOtpResponse(phone, (int) OTP_TTL.toSeconds(), devMode ? code : null);
    }

    @Transactional
    public AuthResponse verifyPhoneOtp(VerifyOtpRequest req) {
        String phone = normalizePhone(req.phoneNumber());
        Instant now = clock.instant();

        PhoneOtp otpRow = otpRepo.findTopByPhoneNumberAndConsumedFalseOrderByCreatedAtDesc(phone)
                .orElseThrow(() -> new IllegalArgumentException("No active OTP found. Request a new code."));

        if (now.isAfter(otpRow.getExpiresAt())) {
            throw new IllegalArgumentException("OTP expired. Please request a new code.");
        }
        if (otpRow.getAttempts() >= MAX_OTP_ATTEMPTS) {
            throw new IllegalArgumentException("Too many invalid attempts. Request a new code.");
        }

        String providedHash = hashOtp(phone, req.otp().trim());
        if (!MessageDigest.isEqual(
                otpRow.getOtpHash().getBytes(StandardCharsets.UTF_8),
                providedHash.getBytes(StandardCharsets.UTF_8)
        )) {
            otpRow.setAttempts(otpRow.getAttempts() + 1);
            otpRepo.save(otpRow);
            throw new IllegalArgumentException("Invalid OTP code.");
        }

        otpRow.setConsumed(true);
        otpRepo.save(otpRow);

        AppUser.Platform platform = req.platform() != null ? req.platform() : AppUser.Platform.UNKNOWN;
        Optional<AppUser> existing = userRepo
                .findByAuthProviderAndProviderSubject(AppUser.AuthProvider.PHONE, phone)
                .or(() -> userRepo.findByPhoneNumber(phone));

        boolean newUser = existing.isEmpty();
        AppUser user;
        if (existing.isPresent()) {
            user = existing.get();
            user.setPlatform(platform);
            if (req.appVersion() != null && !req.appVersion().isBlank()) {
                user.setAppVersion(req.appVersion());
            }
            if (req.displayName() != null && !req.displayName().isBlank()) {
                user.setDisplayName(req.displayName().trim());
            }
            if (isConfiguredAdmin(user.getEmail(), phone)) {
                user.setRole(AppUser.Role.ADMIN);
            }
            user.setLastSeenAt(now);
            user = userRepo.save(user);
        } else {
            AppUser.Role role = isConfiguredAdmin(null, phone) ? AppUser.Role.ADMIN : AppUser.Role.USER;
            String displayName = (req.displayName() != null && !req.displayName().isBlank())
                    ? req.displayName().trim()
                    : phone;
            user = userRepo.save(new AppUser(
                    role,
                    displayName,
                    null,
                    phone,
                    AppUser.AuthProvider.PHONE,
                    phone,
                    platform,
                    req.appVersion(),
                    now
            ));
        }

        linkInstallToUser(req.deviceInstallId(), user.getId(), now);
        String token = jwtService.issueToken(user.getId(), user.getRole());
        return new AuthResponse(token, newUser, UserProfileDto.from(user));
    }

    @Transactional(readOnly = true)
    public UserProfileDto getCurrentUser(Long userId) {
        AppUser user = userRepo.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User account not found"));
        return UserProfileDto.from(user);
    }

    private AuthResponse upsertOAuthUser(
            AppUser.AuthProvider provider,
            String subject,
            String email,
            String displayName,
            AppUser.Platform reqPlatform,
            String appVersion,
            String deviceInstallId
    ) {
        Instant now = clock.instant();
        AppUser.Platform platform = reqPlatform != null ? reqPlatform : AppUser.Platform.UNKNOWN;

        Optional<AppUser> existing = userRepo.findByAuthProviderAndProviderSubject(provider, subject);
        if (existing.isEmpty() && email != null) {
            existing = userRepo.findByEmailIgnoreCase(email);
        }

        boolean newUser = existing.isEmpty();
        AppUser user;
        if (existing.isPresent()) {
            user = existing.get();
            if (displayName != null && !displayName.isBlank()) {
                user.setDisplayName(displayName.trim());
            }
            if (email != null && user.getEmail() == null) {
                user.setEmail(email);
            }
            user.setPlatform(platform);
            if (appVersion != null && !appVersion.isBlank()) {
                user.setAppVersion(appVersion);
            }
            if (isConfiguredAdmin(email != null ? email : user.getEmail(), user.getPhoneNumber())) {
                user.setRole(AppUser.Role.ADMIN);
            }
            user.setLastSeenAt(now);
            user = userRepo.save(user);
        } else {
            AppUser.Role role = isConfiguredAdmin(email, null) ? AppUser.Role.ADMIN : AppUser.Role.USER;
            user = userRepo.save(new AppUser(
                    role,
                    (displayName != null && !displayName.isBlank()) ? displayName.trim() : email,
                    email,
                    null,
                    provider,
                    subject,
                    platform,
                    appVersion,
                    now
            ));
        }

        linkInstallToUser(deviceInstallId, user.getId(), now);
        String token = jwtService.issueToken(user.getId(), user.getRole());
        return new AuthResponse(token, newUser, UserProfileDto.from(user));
    }

    private void linkInstallToUser(String deviceInstallId, Long userId, Instant now) {
        if (deviceInstallId == null || deviceInstallId.isBlank()) return;
        installRepo.findByDeviceInstallId(deviceInstallId.trim()).ifPresent(install -> {
            install.setUserId(userId);
            install.setLastSeenAt(now);
            installRepo.save(install);
        });
    }

    private boolean isConfiguredAdmin(String email, String phone) {
        boolean emailMatch = email != null && !adminEmail.isEmpty()
                && email.trim().toLowerCase(Locale.ROOT).equals(adminEmail);
        boolean phoneMatch = phone != null && !adminPhone.isEmpty()
                && normalizePhone(phone).equals(adminPhone);
        return emailMatch || phoneMatch;
    }

    private String hashOtp(String phone, String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest((phone + ":" + code + ":" + jwtSecret).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    static String normalizePhone(String raw) {
        if (raw == null) return "";
        String cleaned = raw.replaceAll("[\\s\\-()]", "").trim();
        if (cleaned.matches("^\\d{10}$")) {
            return "+91" + cleaned;
        }
        return cleaned;
    }
}
