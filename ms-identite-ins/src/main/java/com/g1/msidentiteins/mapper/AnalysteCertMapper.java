package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.AnalysteCert;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertCreateRequest;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertResponse;
import com.g1.msidentiteins.web.dto.compte.AnalysteCertUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/** Maps {@code analyste_cert} accounts. */
@Mapper(config = CentralMapperConfig.class, uses = CompteMapper.class)
public interface AnalysteCertMapper {

    /** Role fields only; the {@code compte} block is mapped by {@link CompteMapper}. */
    @IgnoreRoleEntityKey
    AnalysteCert toEntity(AnalysteCertCreateRequest request);

    /** Partial update of the role fields: null request fields leave the entity unchanged. */
    @IgnoreRoleEntityKey
    void update(AnalysteCertUpdateRequest request, @MappingTarget AnalysteCert analysteCert);

    @Mapping(target = "compte", source = "user")
    AnalysteCertResponse toResponse(AnalysteCert analysteCert);
}
