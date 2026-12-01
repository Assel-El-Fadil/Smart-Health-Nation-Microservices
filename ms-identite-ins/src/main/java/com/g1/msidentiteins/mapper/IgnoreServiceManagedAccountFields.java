package com.g1.msidentiteins.mapper;

import org.mapstruct.Mapping;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Account fields a request must never set: the service assigns the id, the roles, the status,
 * the password hash, the normalised CIN and email, and the audit fields.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
@Mapping(target = "id", ignore = true)
@Mapping(target = "roles", ignore = true)
@Mapping(target = "cin", ignore = true)
@Mapping(target = "statutCompte", ignore = true)
@Mapping(target = "passwordHash", ignore = true)
@Mapping(target = "email", ignore = true)
@Mapping(target = "createdAt", ignore = true)
@Mapping(target = "updatedAt", ignore = true)
@Mapping(target = "createdBy", ignore = true)
@Mapping(target = "updatedBy", ignore = true)
public @interface IgnoreServiceManagedAccountFields {
}
