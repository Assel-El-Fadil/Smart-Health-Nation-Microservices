package com.g1.msidentiteins.otp;

import com.g1.msidentiteins.config.OtpProperties;
import com.g1.msidentiteins.entity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Properties;

/**
 * E-mails the code to {@code users.email} through the SMTP server of {@code identity.otp.smtp.*}
 * ({@code SMTP_HOST}, ...). Its own mail client on purpose: Spring Boot's mail auto-configuration
 * would also add a mail health check that marks the whole service DOWN when SMTP is unreachable.
 * Without SMTP:
 * <ul>
 *     <li>{@code OTP_LOG_CODES=true} (dev profile default): the code is written to the log instead;</li>
 *     <li>otherwise sending fails (logged as an error) and the user sees the generic message.</li>
 * </ul>
 */
@Component
class MailOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(MailOtpSender.class);

    private final JavaMailSender mailSender;   // null when no SMTP host is configured
    private final OtpProperties properties;

    MailOtpSender(OtpProperties properties) {
        this.properties = properties;
        this.mailSender = properties.smtp().configured() ? mailSender(properties.smtp()) : null;
        if (mailSender == null && !properties.logCodes()) {
            log.warn("No SMTP_HOST configured: one-time passwords cannot be delivered (CIN login unavailable).");
        }
    }

    private static JavaMailSender mailSender(OtpProperties.Smtp smtp) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(smtp.host().trim());
        sender.setPort(smtp.port());
        sender.setDefaultEncoding("UTF-8");
        Properties props = sender.getJavaMailProperties();
        if (smtp.username() != null && !smtp.username().isBlank()) {
            sender.setUsername(smtp.username());
            sender.setPassword(smtp.password());
            props.put("mail.smtp.auth", "true");
        }
        props.put("mail.smtp.starttls.enable", String.valueOf(smtp.starttls()));
        props.put("mail.smtp.starttls.required", String.valueOf(smtp.starttls()));
        props.put("mail.smtp.connectiontimeout", "5000");
        props.put("mail.smtp.timeout", "5000");
        props.put("mail.smtp.writetimeout", "5000");
        return sender;
    }

    @Override
    public void send(User account, String code, Duration validity) {
        JavaMailSender sender = mailSender;
        if (sender == null) {
            if (properties.logCodes()) {
                log.warn("[DEV] One-time password for {} (account {}): {}  (no SMTP configured; OTP_LOG_CODES=true)",
                        account.getEmail(), account.getId(), code);
                return;
            }
            throw new IllegalStateException("No OTP delivery channel: set SMTP_HOST (or OTP_LOG_CODES=true in dev).");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mailFrom());
        message.setTo(account.getEmail());
        message.setSubject(properties.mailSubject());
        message.setText("""
                Bonjour %s %s,

                Votre code de connexion est : %s

                Il est valable %d minutes et ne peut être utilisé qu'une seule fois.
                Si vous n'êtes pas à l'origine de cette demande, ignorez ce message.
                """.formatted(account.getPrenom(), account.getNom(), code, Math.max(1, validity.toMinutes())));
        sender.send(message);
        log.info("One-time password e-mailed to account {}.", account.getId());
    }
}
