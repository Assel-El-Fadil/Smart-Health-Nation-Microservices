package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.DeclarantHopital;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalCreateRequest;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalResponse;
import com.g1.msidentiteins.web.dto.compte.DeclarantHopitalUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

/** Maps {@code declarant_hopital} accounts with their établissement affectations. */
@Mapper(config = CentralMapperConfig.class, uses = {CompteMapper.class, AffectationMapper.class})
public interface DeclarantHopitalMapper {

    /** Role fields only; the {@code compte} block is mapped by {@link CompteMapper}. */
    @IgnoreRoleEntityKey
    DeclarantHopital toEntity(DeclarantHopitalCreateRequest request);

    /** Partial update of the role fields: null request fields leave the entity unchanged. */
    @IgnoreRoleEntityKey
    void update(DeclarantHopitalUpdateRequest request, @MappingTarget DeclarantHopital declarantHopital);

    @Mapping(target = "compte", source = "declarantHopital.user")
    @Mapping(target = "affectations", source = "affectations")
    DeclarantHopitalResponse toResponse(DeclarantHopital declarantHopital, List<AffectationEtablissement> affectations);
}
