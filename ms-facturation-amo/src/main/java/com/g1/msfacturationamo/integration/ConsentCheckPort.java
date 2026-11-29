package com.g1.msfacturationamo.integration;

/** Optional care-allowed check (Q17): fail closed when a real adapter is enabled. */
public interface ConsentCheckPort {

    boolean careAllowed(String ins);
}
