package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.SuperAdminService;
import com.g1.msidentiteins.web.dto.compte.SuperAdminCreateRequest;
import com.g1.msidentiteins.web.dto.compte.CompteResponse;
import com.g1.msidentiteins.web.dto.compte.SuperAdminUpdateRequest;
import com.g1.msidentiteins.web.dto.compte.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * {@code SUPER_ADMIN} accounts. Stricter than the other account controllers: only a SUPER_ADMIN
 * user may call it; the back-office client scope {@code comptes.gestion} is NOT enough, so a machine
 * client can never create an administrator.
 * <p>
 * Deliberately not a subclass of {@link AbstractCompteSimpleController}: inherited methods would be
 * secured by the base class's {@code @PreAuthorize}, which accepts the scope.
 */
@RestController
@RequestMapping(ComptesApi.SUPER_ADMINS)
@PreAuthorize(MethodSecurityConfig.IS_SUPER_ADMIN)
public class SuperAdminController {

    private final SuperAdminService service;

    public SuperAdminController(SuperAdminService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<CompteResponse> create(@Valid @RequestBody SuperAdminCreateRequest request) {
        CompteResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public CompteResponse getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @GetMapping
    public PageResponse<CompteResponse> getAll(@PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.of(service.getAll(pageable));
    }

    @PatchMapping("/{id}")
    public CompteResponse update(@PathVariable Long id, @Valid @RequestBody SuperAdminUpdateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
