package com.expensemanager.api;

import com.expensemanager.api.dto.AuthAndAdminDtos.*;
import com.expensemanager.security.AuthenticatedUser;
import com.expensemanager.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/google")
    public AuthResponse loginWithGoogle(@Valid @RequestBody OAuthLoginRequest request) {
        return authService.loginWithGoogle(request);
    }

    @PostMapping("/apple")
    public AuthResponse loginWithApple(@Valid @RequestBody OAuthLoginRequest request) {
        return authService.loginWithApple(request);
    }

    @PostMapping("/phone/request-otp")
    public RequestOtpResponse requestPhoneOtp(@Valid @RequestBody RequestOtpRequest request) {
        return authService.requestPhoneOtp(request);
    }

    @PostMapping("/phone/verify-otp")
    public AuthResponse verifyPhoneOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return authService.verifyPhoneOtp(request);
    }

    @GetMapping("/me")
    public UserProfileDto me(HttpServletRequest httpReq) {
        Long userId = AuthenticatedUser.requireFrom(httpReq).userId();
        return authService.getCurrentUser(userId);
    }
}
