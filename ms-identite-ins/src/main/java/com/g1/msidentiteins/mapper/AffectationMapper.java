package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.web.dto.compte.AffectationRequest;
import com.g1.msidentiteins.web.dto.compte.AffectationResponse;
import com.g1.msidentiteins.web.dto.compte.AffectationUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

/**
 * Maps établissement affectations between requests, entities and responses. The account, the role and
 * the établissement of an existing affectation are set by the service, never by a request.
 */
@Mapper(config = CentralMapperConfig.class)
public interface AffectationMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "role", ignore = true)
    AffectationEtablissement toEntity(AffectationRequest request);

    /** The établissement of an existing affectation never changes. */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "etablissementId", ignore = true)
    void update(AffectationUpdateRequest request, @MappingTarget AffectationEtablissement affectation);

    AffectationResponse toResponse(AffectationEtablissement affectation);

    List<AffectationResponse> toResponses(List<AffectationEtablissement> affectations);
}
