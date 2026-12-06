package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.Medecin;
import com.g1.msidentiteins.web.dto.compte.MedecinCreateRequest;
import com.g1.msidentiteins.web.dto.compte.MedecinResponse;
import com.g1.msidentiteins.web.dto.compte.MedecinUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

/** Maps {@code medecin} accounts with their établissement affectations. */
@Mapper(config = CentralMapperConfig.class, uses = {CompteMapper.class, AffectationMapper.class})
public interface MedecinMapper {

    /** Role fields only; the {@code compte} block is mapped by {@link CompteMapper}. */
    @IgnoreRoleEntityKey
    @Mapping(target = "inpe", ignore = true)
    Medecin toEntity(MedecinCreateRequest request);

    /** Partial update of the role fields: null request fields leave the entity unchanged. */
    @IgnoreRoleEntityKey
    @Mapping(target = "inpe", ignore = true)
    void update(MedecinUpdateRequest request, @MappingTarget Medecin medecin);

    @Mapping(target = "compte", source = "medecin.user")
    @Mapping(target = "affectations", source = "affectations")
    MedecinResponse toResponse(Medecin medecin, List<AffectationEtablissement> affectations);
}
