package com.expensemanager.api;

import com.expensemanager.api.dto.AuthAndAdminDtos.*;
import com.expensemanager.service.TelemetryAndAdminService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Strictly protected by JwtAuthFilter (requires Role.ADMIN; normal USER receives 403 Forbidden).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final TelemetryAndAdminService adminService;

    public AdminController(TelemetryAndAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    public AdminOverviewResponse getOverview() {
        return adminService.getAdminOverview();
    }

    @GetMapping("/users")
    public List<UserProfileDto> listUsers() {
        return adminService.listRecentUsers();
    }

    @GetMapping("/errors")
    public AdminErrorsResponse listErrors(@RequestParam(defaultValue = "false") boolean unresolvedOnly) {
        return adminService.listErrors(unresolvedOnly);
    }

    @PatchMapping("/errors/{id}/resolve")
    public ErrorLogDto resolveError(@PathVariable Long id) {
        return adminService.resolveError(id);
    }
}
