package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.PrescriptionVerification;

public interface PrescriptionVerificationPort {

    PrescriptionVerification verify(String prescriptionReference);
}
