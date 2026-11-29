package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.FraudCheckCommand;
import com.g1.msfacturationamo.web.dto.FraudDecision;

/** Q13 option (b): no HTTP call to ms-ia-fraude, no risk score invented. */
public class StubFraudCheckPort implements FraudCheckPort {

    @Override
    public FraudDecision check(FraudCheckCommand command) {
        return new FraudDecision("ACCEPTE", "STUB");
    }
}
