package com.g1.msidentiteins.mapper;

import org.mapstruct.Mapping;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Role-table key fields ({@code user_id} / {@code user}) are set by the service, never by a request. */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.METHOD)
@Mapping(target = "userId", ignore = true)
@Mapping(target = "user", ignore = true)
public @interface IgnoreRoleEntityKey {
}
