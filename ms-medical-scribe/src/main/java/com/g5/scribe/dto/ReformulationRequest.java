package com.g5.scribe.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
public record ReformulationRequest(@NotNull @Valid ClinicalReport currentDraft,
 @Pattern(regexp="motif_consultation|histoire_clinique|antecedents_allergies|examen_observations|evaluation_diagnostic|traitement_conduite|recommandations_suivi|conclusion_clinique|examens_complementaires") String section,
 RewriteStyle style, @Size(min=1,max=4) List<@NotNull RewriteOption> options,
 @Pattern(regexp="SECTION|FULL_REPORT") String scope) {
 public ReformulationRequest {
  section=ReportFieldMapping.toStorage(section);
  if(options==null)options=List.of(RewriteOption.from(style==null?RewriteStyle.IMPROVE:style));
  if(scope==null)scope=section==null?"FULL_REPORT":"SECTION";
 }
 @AssertTrue(message="Choisissez une seule intention : concis ou détaillé, avec au moins une option et une portée cohérente.")
 public boolean isConsistent(){return options!=null&&!options.isEmpty()&&options.stream().noneMatch(Objects::isNull)&&new HashSet<>(options).size()==options.size()
  &&!(options.contains(RewriteOption.MAKE_CONCISE)&&options.contains(RewriteOption.EXPAND_WORDING))
  &&(("SECTION".equals(scope)&&section!=null)||("FULL_REPORT".equals(scope)&&section==null))&&!(style!=null&&options.size()>1);}
 public ReformulationRequest(ClinicalReport draft,String section){this(draft,section,null,null,null);}
 public ReformulationRequest(ClinicalReport draft,String section,RewriteStyle style){this(draft,section,style,null,null);}
}
