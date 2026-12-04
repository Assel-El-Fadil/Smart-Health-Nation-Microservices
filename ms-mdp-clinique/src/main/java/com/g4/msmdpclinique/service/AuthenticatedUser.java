package com.g4.msmdpclinique.service;

import com.g4.msmdpclinique.security.RoleNormalizer;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The caller of one request, as recorded in {@code AuditEvent.agent}. Identity is the {@code inpe}
 * claim when present, else {@code uid:<uid>} for other users, else the token subject (machines).
 */
public record AuthenticatedUser(String type, String identity, List<String> matrixRoles, String network) {

    private static final Pattern INPE = Pattern.compile("INPE\\d{9}");

    public static AuthenticatedUser from(Jwt jwt, String network) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        List<String> matrixRoles = roles == null ? List.of()
                : roles.stream().map(RoleNormalizer::toMatrixRole).filter(Objects::nonNull).toList();
        String inpe = jwt.getClaimAsString("inpe");
        String uid = jwt.getClaimAsString("uid");

        boolean human = uid != null || (roles != null && !roles.isEmpty());
        String identity;
        if (inpe != null && INPE.matcher(inpe).matches()) {
            identity = inpe;
        } else if (uid != null) {
            identity = "uid:" + uid;
        } else {
            identity = Objects.requireNonNullElse(jwt.getSubject(), "unknown");
        }
        return new AuthenticatedUser(human ? "human" : "system", identity, matrixRoles, network);
    }

    /** For refusals, where no role granted anything. */
    public String firstRole() {
        return matrixRoles.isEmpty() ? null : matrixRoles.get(0);
    }
}
