package com.expensemanager.security;

import com.expensemanager.entity.AppUser;
import jakarta.servlet.http.HttpServletRequest;

public record AuthenticatedUser(
        Long userId,
        AppUser.Role role
) {
    public static final String REQUEST_ATTR = "AUTHENTICATED_USER";

    public static AuthenticatedUser requireFrom(HttpServletRequest request) {
        AuthenticatedUser user = (AuthenticatedUser) request.getAttribute(REQUEST_ATTR);
        if (user == null) {
            throw new IllegalStateException("Authenticated user not present on request");
        }
        return user;
    }

    public static AuthenticatedUser optionalFrom(HttpServletRequest request) {
        return (AuthenticatedUser) request.getAttribute(REQUEST_ATTR);
    }
}
