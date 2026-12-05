package com.g5.scribe.dto;
import java.util.Map;
/** Explicit compatibility between business names and the existing persisted REST contract. */
public final class ReportFieldMapping {
 private ReportFieldMapping(){}
 public static final Map<String,String> BUSINESS_TO_STORAGE=Map.ofEntries(Map.entry("motifConsultation","motif_consultation"),Map.entry("histoireMaladie","histoire_clinique"),Map.entry("antecedentsAllergies","antecedents_allergies"),Map.entry("examenClinique","examen_observations"),Map.entry("examensComplementaires","examens_complementaires"),Map.entry("evaluationDiagnostic","evaluation_diagnostic"),Map.entry("priseEnCharge","traitement_conduite"),Map.entry("recommandationsSuivi","recommandations_suivi"),Map.entry("conclusionClinique","conclusion_clinique"));
 public static String toStorage(String field){return field==null?null:BUSINESS_TO_STORAGE.getOrDefault(field,field);}
}
