package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.AffectationEtablissement;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.web.dto.compte.ReceptionnisteResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

/** RECEPTIONNISTE has no role table: its response is the account plus its affectations. */
@Mapper(config = CentralMapperConfig.class, uses = {CompteMapper.class, AffectationMapper.class})
public interface ReceptionnisteMapper {

    @Mapping(target = "compte", source = "user")
    @Mapping(target = "affectations", source = "affectations")
    ReceptionnisteResponse toResponse(User user, List<AffectationEtablissement> affectations);
}
