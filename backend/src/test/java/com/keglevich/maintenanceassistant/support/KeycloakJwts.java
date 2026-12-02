package com.keglevich.maintenanceassistant.support;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

/**
 * Tokens shaped like the ones Keycloak issues for the maintenance realm, for the web-slice and
 * security suites.
 *
 * <p>The suites hand these to the application's own {@code JwtAuthenticationConverter}, so the
 * realm roles go through the same mapping as in production; only the signature is skipped, because
 * no suite is about the signature. One builder keeps every suite on the same issuer, audience and
 * claim layout: a claim that changes in the realm changes here once.
 */
public final class KeycloakJwts {

    private KeycloakJwts() {
    }

    /**
     * A token for {@code username} carrying {@code realmRoles}. The subject is derived from the
     * username, so two users in one test get two subjects.
     */
    public static Jwt keycloakToken(String username, String... realmRoles) {
        return keycloakTokenWithSubject(
                "00000000-0000-0000-0000-0000000000" + username.length(), username, realmRoles);
    }

    /** As {@link #keycloakToken(String, String...)}, with the subject given explicitly. */
    public static Jwt keycloakTokenWithSubject(String subject, String username, String... realmRoles) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .claim("iss", "http://localhost:8081/realms/maintenance")
                .claim("aud", List.of("backend"))
                .claim("azp", "frontend")
                .claim("sub", subject)
                .claim("preferred_username", username)
                .claim("realm_access", Map.of("roles", List.of(realmRoles)))
                .build();
    }
}
