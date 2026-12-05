package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.web.dto.compte.CompteCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import com.g1.msidentiteins.web.dto.compte.CompteUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * The account fields common to every role, mapped once. Role mappers reuse it for their
 * {@code compte} block. Responses never contain a password or its hash.
 */
@Mapper(config = CentralMapperConfig.class)
public interface CompteMapper {

    @IgnoreServiceManagedAccountFields
    User toUser(CompteCreateRequest request);

    /** Partial update: null request fields leave the entity unchanged. */
    @IgnoreServiceManagedAccountFields
    void updateUser(CompteUpdateRequest request, @MappingTarget User user);

    @Mapping(target = "roles", expression = "java(user.rolesInOrder())")
    CompteResponse toResponse(User user);
}
