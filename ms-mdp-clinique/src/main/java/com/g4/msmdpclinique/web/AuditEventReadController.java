package com.g4.msmdpclinique.web;

import com.g4.msmdpclinique.fhir.mapper.AuditEventMapper;
import com.g4.msmdpclinique.fhir.search.DateRangeFilter;
import com.g4.msmdpclinique.service.AuditEventSearchService;
import com.g4.msmdpclinique.web.dto.fhir.FhirBundle;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

/** Forensic AuditEvent search endpoint (S3 M4 query). */
@RestController
public class AuditEventReadController {

    private final AuditEventSearchService searchService;
    private final AuditEventMapper auditEventMapper;

    public AuditEventReadController(AuditEventSearchService searchService, AuditEventMapper auditEventMapper) {
        this.searchService = searchService;
        this.auditEventMapper = auditEventMapper;
    }

    @GetMapping("/fhir/v1/mdp/AuditEvent")
    public FhirBundle search(
            @RequestParam(value = "agent", required = false) String agent,
            @RequestParam(value = "date", required = false) List<String> date,
            @RequestParam(value = "_count", required = false) Integer count,
            @RequestParam(value = "_page", required = false) Integer page) {
        requireAgentAndWindow(agent, date);
        AuditEventSearchService.Page result = searchService.search(agent, date, count, page);
        var events = result.items().stream()
                .map(auditEventMapper::toFhir)
                .toList();

        List<FhirBundle.Link> links = null;
        if (result.hasNext()) {
            UriComponentsBuilder nextUri = UriComponentsBuilder.fromPath("/fhir/v1/mdp/AuditEvent")
                    .queryParam("_count", result.count())
                    .queryParam("_page", result.page() + 1);
            if (agent != null && !agent.isBlank()) {
                nextUri.queryParam("agent", agent.trim());
            }
            if (date != null) {
                for (String d : date) {
                    if (d != null && !d.isBlank()) {
                        nextUri.queryParam("date", d);
                    }
                }
            }
            links = List.of(new FhirBundle.Link("next", nextUri.build().toUriString()));
        }

        return FhirBundle.searchset(events, result.total(), links);
    }

    /** DPI_Reference.md §4.3: the journal is read by account and time window, never in bulk. */
    private static void requireAgentAndWindow(String agent, List<String> date) {
        DateRangeFilter range = DateRangeFilter.parse(date);
        boolean from = range.fromInclusive() != null || range.fromExclusive() != null;
        boolean to = range.toInclusive() != null || range.toExclusive() != null;
        if (agent == null || agent.isBlank() || !from || !to) {
            throw new BadRequestException("Les paramètres agent et date (ge et le) sont obligatoires.");
        }
    }
}
