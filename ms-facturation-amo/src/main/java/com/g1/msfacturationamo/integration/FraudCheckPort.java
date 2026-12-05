package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.FraudCheckCommand;
import com.g1.msfacturationamo.web.dto.FraudDecision;

/** Extension point only (Q13 option b): no real call to ms-ia-fraude from this module. */
public interface FraudCheckPort {

    FraudDecision check(FraudCheckCommand command);
}
