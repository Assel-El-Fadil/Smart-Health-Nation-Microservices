package com.g1.msfacturationamo.integration;

/** Dev/test default (Q17): care is allowed, no DGSN or consent-service call. */
public class StubConsentCheckPort implements ConsentCheckPort {

    @Override
    public boolean careAllowed(String ins) {
        return true;
    }
}
