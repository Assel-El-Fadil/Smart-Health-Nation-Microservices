package com.g1.msidentiteins.otp;

import com.g1.msidentiteins.entity.User;

import java.time.Duration;

/**
 * Delivers a one-time password to the account holder. Today: e-mail ({@link MailOtpSender}); an SMS
 * implementation (to {@code users.telephone}) can be added behind this interface later.
 */
public interface OtpSender {

    /** Sends {@code code} to the account; throws if it could not be delivered (the code is then not kept). */
    void send(User account, String code, Duration validity);
}
