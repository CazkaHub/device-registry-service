package com.cazka.deviceregistry.config;

import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

@Getter
@AllArgsConstructor
public class JwtPrincipal {

    private final UUID userId;
    private final String username;
    private final String role;

    public static UUID extractUserId(Authentication authentication) {
        if (authentication == null
                || !(authentication.getPrincipal() instanceof JwtPrincipal principal)) {
            throw new AccessDeniedException("Principal tidak valid");
        }
        return principal.getUserId();
    }
}
