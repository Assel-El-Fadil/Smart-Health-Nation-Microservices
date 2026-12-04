package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.Pharmacien;
import com.g1.msidentiteins.web.dto.compte.PharmacienResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps {@code pharmacien} accounts (the {@code compte} block by {@link CompteMapper}). */
@Mapper(config = CentralMapperConfig.class, uses = CompteMapper.class)
public interface PharmacienMapper {

    @Mapping(target = "compte", source = "user")
    PharmacienResponse toResponse(Pharmacien pharmacien);
}
