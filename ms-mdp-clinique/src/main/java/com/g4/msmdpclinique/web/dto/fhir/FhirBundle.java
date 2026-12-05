package com.g4.msmdpclinique.web.dto.fhir;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/** FHIR R4 Bundle for searchset and collection responses. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FhirBundle(
        String resourceType,
        String type,
        Integer total,
        List<Entry> entry) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Entry(Object resource) {
    }

    public static FhirBundle searchset(List<?> resources) {
        List<Entry> entries = resources.stream().map(Entry::new).toList();
        return new FhirBundle("Bundle", "searchset", entries.size(), entries);
    }

    public static FhirBundle collection(List<?> resources) {
        List<Entry> entries = resources.stream().map(Entry::new).toList();
        return new FhirBundle("Bundle", "collection", null, entries);
    }
}
