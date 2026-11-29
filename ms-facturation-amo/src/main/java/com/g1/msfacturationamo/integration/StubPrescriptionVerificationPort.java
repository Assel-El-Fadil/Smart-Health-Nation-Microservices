package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.PrescriptionVerification;

import java.util.regex.Pattern;

/**
 * Dev/test only. Checks a format, never an authorization: no prescription is invented or
 * considered medically valid by this stub.
 */
public class StubPrescriptionVerificationPort implements PrescriptionVerificationPort {

    private static final Pattern REFERENCE = Pattern.compile("ORD-\\d{4}-\\d{5}");

    @Override
    public PrescriptionVerification verify(String prescriptionReference) {
        if (prescriptionReference != null && REFERENCE.matcher(prescriptionReference).matches()) {
            return new PrescriptionVerification(true, null);
        }
        return new PrescriptionVerification(false, "PRESCRIPTION_INVALIDE");
    }
}
