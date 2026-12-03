package com.g1.msidentiteins.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * One-time-password login ({@code identity.otp.*}, env {@code OTP_*}).
 *
 * @param length         number of digits of the code
 * @param ttl            how long a code stays valid
 * @param maxAttempts    wrong codes allowed before the code is discarded (a new one must be requested)
 * @param resendCooldown minimum delay between two codes for the same account
 * @param mailFrom       sender address of the OTP e-mails
 * @param mailSubject    subject of the OTP e-mails
 * @param logCodes       DEV ONLY: write the code to the log when no SMTP server is configured
 * @param smtp           SMTP server for the OTP e-mails; none when {@code host} is blank
 */
@Validated
@ConfigurationProperties("identity.otp")
public record OtpProperties(
        @DefaultValue("6") @Min(4) @Max(10) int length,
        @DefaultValue("5m") @NotNull Duration ttl,
        @DefaultValue("5") @Min(1) @Max(10) int maxAttempts,
        @DefaultValue("60s") @NotNull Duration resendCooldown,
        @DefaultValue("no-reply@smart-health.local") @NotBlank String mailFrom,
        @DefaultValue("Votre code de connexion Smart Health") @NotBlank String mailSubject,
        @DefaultValue("false") boolean logCodes,
        @DefaultValue Smtp smtp) {

    /**
     * @param host     SMTP host ({@code SMTP_HOST}); blank = no e-mail sending
     * @param port     SMTP port (587 = submission with STARTTLS)
     * @param username login, if the server requires authentication
     * @param password its password (never logged)
     * @param starttls upgrade the connection with STARTTLS
     */
    public record Smtp(
            String host,
            @DefaultValue("587") int port,
            String username,
            String password,
            @DefaultValue("true") boolean starttls) {

        public boolean configured() {
            return host != null && !host.isBlank();
        }

        @Override
        public String toString() {   // never log the password
            return "Smtp[host=" + host + ", port=" + port + ", username=" + username + ", starttls=" + starttls + "]";
        }
    }
}
