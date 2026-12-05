package com.g4.mscertificationdmia.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** The role strings expected in the JWT `roles` claim. Adapt here when Groupe D confirms them. */
@ConfigurationProperties(prefix = "s2.roles")
public record RolesProperties(
        @DefaultValue("CHERCHEUR") String researcher,
        @DefaultValue("AGENT_AGENCE") String agent,
        @DefaultValue("MEMBRE_COMITE") String committee,
        @DefaultValue("ANALYSTE_CERT") String analyst) {
}
