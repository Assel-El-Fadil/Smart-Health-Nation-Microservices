package ma.smarthealth.g5.portal.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MockLoginRequest(
        @NotBlank
        @Pattern(regexp = "doctor-demo|receptionist-demo", message = "Unknown local demo account")
        String demoUserId) {
}
