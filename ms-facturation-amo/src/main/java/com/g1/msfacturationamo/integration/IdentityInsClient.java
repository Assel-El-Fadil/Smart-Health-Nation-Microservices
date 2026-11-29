package com.g1.msfacturationamo.integration;

import com.g1.msfacturationamo.web.dto.InsEligibility;

/** Real adapter for the identity service; never stubbed (no invented rights). */
public interface IdentityInsClient {

    InsEligibility verify(String ins);
}
