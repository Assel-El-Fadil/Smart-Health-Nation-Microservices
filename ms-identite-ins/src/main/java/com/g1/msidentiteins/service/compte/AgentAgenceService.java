package com.g1.msidentiteins.service.compte;

import com.g1.msidentiteins.entity.AgentAgence;
import com.g1.msidentiteins.entity.Role;
import com.g1.msidentiteins.entity.StatutAffectation;
import com.g1.msidentiteins.entity.User;
import com.g1.msidentiteins.mapper.AgentAgenceMapper;
import com.g1.msidentiteins.repository.AgentAgenceRepository;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceCreateRequest;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceResponse;
import com.g1.msidentiteins.web.dto.compte.AgentAgenceUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** {@link Role#AGENT_AGENCE} accounts (G1, S1 + S2). */
@Service
@Transactional
public class AgentAgenceService extends AbstractUserRoleService<AgentAgenceCreateRequest, AgentAgenceUpdateRequest, AgentAgenceResponse> {

    private final AgentAgenceRepository agents;
    private final AgentAgenceMapper mapper;

    public AgentAgenceService(CompteSupport comptes, AgentAgenceRepository agents, AgentAgenceMapper mapper) {
        super(comptes);
        this.agents = agents;
        this.mapper = mapper;
    }

    @Override
    protected Role role() {
        return Role.AGENT_AGENCE;
    }

    @Override
    public AgentAgenceResponse create(AgentAgenceCreateRequest request) {
        String matricule = request.matriculeAgence().trim();
        if (agents.existsByMatriculeAgence(matricule)) {
            throw CompteErrors.identifiantDejaUtilise("matricule_agence");
        }
        User user = createUser(request.compte());
        AgentAgence agent = mapper.toEntity(request);
        agent.setUser(user);
        agent.setMatriculeAgence(matricule);
        if (agent.getStatutAffectation() == null) {
            agent.setStatutAffectation(StatutAffectation.ACTIVE);
        }
        return mapper.toResponse(agents.save(agent));
    }

    @Override
    @Transactional(readOnly = true)
    public AgentAgenceResponse getById(Long id) {
        return mapper.toResponse(requireAgent(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AgentAgenceResponse> getAll(Pageable pageable) {
        return agents.findAllBy(pageable).map(mapper::toResponse);
    }

    @Override
    public AgentAgenceResponse update(Long id, AgentAgenceUpdateRequest request) {
        AgentAgence agent = requireAgent(id);
        if (request.matriculeAgence() != null) {
            String matricule = request.matriculeAgence().trim();
            if (agents.existsByMatriculeAgenceAndUserIdNot(matricule, id)) {
                throw CompteErrors.identifiantDejaUtilise("matricule_agence");
            }
        }
        mapper.update(request, agent);
        if (request.matriculeAgence() != null) {
            agent.setMatriculeAgence(request.matriculeAgence().trim());
        }
        applyCompteUpdate(agent.getUser(), request.compte());
        return mapper.toResponse(agent);
    }

    private AgentAgence requireAgent(Long id) {
        requireUser(id);
        return agents.findWithUserByUserId(id).orElseThrow(() -> CompteErrors.compteIntrouvable(id));
    }

    @Override
    protected void deleteRoleData(Long userId) {
        agents.deleteById(userId);
    }
}
