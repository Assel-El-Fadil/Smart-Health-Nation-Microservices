package com.g1.msidentiteins.web.compte;

import com.g1.msidentiteins.security.MethodSecurityConfig;
import com.g1.msidentiteins.service.compte.ComptePatientService;
import com.g1.msidentiteins.web.dto.compte.ComptePatientCreateRequest;
import com.g1.msidentiteins.web.dto.compte.ComptePatientResponse;
import com.g1.msidentiteins.web.dto.compte.ComptePatientUpdateRequest;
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
 * {@code PATIENT} login accounts, linked to an MPI identity by its INS. Same endpoints as the other
 * account controllers (create, read, list, partial update, delete), but receptionists may use them
 * too, so it does not extend {@link AbstractCompteController} (whose class-level rule is
 * account managers only).
 * <ul>
 *     <li>{@code POST /}: {@code {"ins", "email", "telephone"}}; name and CIN come from the identity;</li>
 *     <li>responses: {@code {"compte": {...}, "ins": "..."}}.</li>
 * </ul>
 */
@RestController
@RequestMapping(ComptesApi.PATIENTS)
@PreAuthorize(MethodSecurityConfig.CAN_MANAGE_PATIENT_ACCOUNTS)
public class ComptePatientController {

    private final ComptePatientService service;

    public ComptePatientController(ComptePatientService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ComptePatientResponse> create(@Valid @RequestBody ComptePatientCreateRequest request) {
        ComptePatientResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.compte().id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public ComptePatientResponse getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @GetMapping
    public PageResponse<ComptePatientResponse> getAll(@PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.of(service.getAll(pageable));
    }

    @PatchMapping("/{id}")
    public ComptePatientResponse update(@PathVariable Long id, @Valid @RequestBody ComptePatientUpdateRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
