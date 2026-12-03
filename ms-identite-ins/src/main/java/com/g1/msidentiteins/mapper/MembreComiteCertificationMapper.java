package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.MembreComiteCertification;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationCreateRequest;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationResponse;
import com.g1.msidentiteins.web.dto.compte.MembreComiteCertificationUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/** Maps {@code membre_comite_certification} accounts. */
@Mapper(config = CentralMapperConfig.class, uses = CompteMapper.class)
public interface MembreComiteCertificationMapper {

    /** Role fields only; the {@code compte} block is mapped by {@link CompteMapper}. */
    @IgnoreRoleEntityKey
    MembreComiteCertification toEntity(MembreComiteCertificationCreateRequest request);

    /** Partial update of the role fields: null request fields leave the entity unchanged. */
    @IgnoreRoleEntityKey
    void update(MembreComiteCertificationUpdateRequest request, @MappingTarget MembreComiteCertification membreComiteCertification);

    @Mapping(target = "compte", source = "user")
    MembreComiteCertificationResponse toResponse(MembreComiteCertification membreComiteCertification);
}
