package com.expensemanager.api;

import com.expensemanager.api.dto.AuthAndAdminDtos.*;
import com.expensemanager.security.AuthenticatedUser;
import com.expensemanager.service.TelemetryAndAdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/telemetry")
public class TelemetryController {

    private final TelemetryAndAdminService telemetryService;

    public TelemetryController(TelemetryAndAdminService telemetryService) {
        this.telemetryService = telemetryService;
    }

    @PostMapping("/install")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Boolean> recordInstall(
            HttpServletRequest httpReq,
            @Valid @RequestBody InstallPingRequest request
    ) {
        AuthenticatedUser principal = AuthenticatedUser.optionalFrom(httpReq);
        telemetryService.recordInstallPing(request, principal != null ? principal.userId() : null);
        return Map.of("recorded", true);
    }

    @PostMapping("/errors")
    @ResponseStatus(HttpStatus.CREATED)
    public ErrorLogDto reportError(
            HttpServletRequest httpReq,
            @Valid @RequestBody ReportErrorRequest request
    ) {
        AuthenticatedUser principal = AuthenticatedUser.optionalFrom(httpReq);
        return telemetryService.recordClientError(request, principal != null ? principal.userId() : null);
    }
}
