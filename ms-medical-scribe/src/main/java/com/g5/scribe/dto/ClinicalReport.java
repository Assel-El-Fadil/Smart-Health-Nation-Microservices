package com.g5.scribe.dto;
import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.*;
public record ClinicalReport(
 @JsonProperty("motif_consultation") @JsonAlias({"motifConsultation","motif"}) @NotBlank @Size(max=10000) String motif,
 @JsonProperty("histoire_clinique") @JsonAlias({"histoireMaladie"}) @NotBlank @Size(max=50000) String histoire,
 @JsonProperty("examen_observations") @JsonAlias({"examenClinique","observations"}) @NotBlank @Size(max=50000) String observations,
 @JsonProperty("evaluation_diagnostic") @JsonAlias({"evaluationDiagnostic","evaluation"}) @NotBlank @Size(max=10000) String evaluation,
 @JsonProperty("traitement_conduite") @JsonAlias({"priseEnCharge","plan"}) @NotBlank @Size(max=10000) String plan,
 @JsonProperty("recommandations_suivi") @JsonAlias({"recommandationsSuivi"}) @NotBlank @Size(max=10000) String suivi,
 @JsonProperty("antecedents_allergies") @JsonAlias({"antecedentsAllergies"}) @NotBlank @Size(max=10000) String antecedents,
 @JsonProperty("conclusion_clinique") @JsonAlias({"conclusionClinique"}) @NotBlank @Size(max=10000) String conclusion,
 @JsonProperty("examens_complementaires") @JsonAlias({"examensComplementaires"}) @NotBlank @Size(max=10000) String examens) {
 // Compatibility with persisted phase-1 drafts: the two new sections were not provided.
 public ClinicalReport {if(histoire==null)histoire="Non précisé";if(suivi==null)suivi="Non précisé";if(antecedents==null)antecedents="Non précisé";if(conclusion==null)conclusion="Non précisé";if(examens==null)examens="Non précisé";}
 public ClinicalReport(String motif,String observations,String evaluation,String plan){this(motif,"Non précisé",observations,evaluation,plan,"Non précisé","Non précisé","Non précisé","Non précisé");}
}