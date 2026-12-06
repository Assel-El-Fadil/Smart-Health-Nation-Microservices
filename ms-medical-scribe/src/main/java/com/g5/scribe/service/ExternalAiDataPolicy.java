package com.g5.scribe.service;
import com.g5.scribe.config.AiProperties;
import com.g5.scribe.domain.ScribeJob;
import com.g5.scribe.exception.ScribeException;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.core.env.*;
@Component
public class ExternalAiDataPolicy {
 private final AiProperties ai;private final ConsultationAccess consultations;private final Environment env;
 public ExternalAiDataPolicy(AiProperties ai,ConsultationAccess c,Environment env){this.ai=ai;consultations=c;this.env=env;}
 public void requireAllowed(ScribeJob job){
  if(!ai.getMode().equals("real"))return;
  var context=consultations.require(job.patientIns,job.encounterId);
  if(!env.acceptsProfiles(Profiles.of("local","test"))||!context.fictitious())throw new ScribeException(HttpStatus.FORBIDDEN,"Le traitement de données de santé réelles par un service IA externe n'est pas autorisé dans cette application.");
  if(job.fictitiousDataConfirmedAt==null)throw new ScribeException(HttpStatus.PRECONDITION_REQUIRED,"Confirmez que les informations utilisées pour ce test sont entièrement fictives.");
 }
}