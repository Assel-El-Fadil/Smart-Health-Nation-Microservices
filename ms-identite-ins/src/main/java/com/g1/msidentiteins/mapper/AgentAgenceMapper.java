package com.g1.msidentiteins.mapper;

import com.g1.msidentiteins.entity.AgentAgence;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceCreateRequest;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceResponse;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/** Maps {@code agent_agence} accounts. */
@Mapper(config = CentralMapperConfig.class, uses = CompteMapper.class)
public interface AgentAgenceMapper {

    /** Role fields only; the {@code compte} block is mapped by {@link CompteMapper}. */
    @IgnoreRoleEntityKey
    AgentAgence toEntity(AgentAgenceCreateRequest request);

    /** Partial update of the role fields: null request fields leave the entity unchanged. */
    @IgnoreRoleEntityKey
    void update(AgentAgenceUpdateRequest request, @MappingTarget AgentAgence agentAgence);

    @Mapping(target = "compte", source = "user")
    AgentAgenceResponse toResponse(AgentAgence agentAgence);
}
