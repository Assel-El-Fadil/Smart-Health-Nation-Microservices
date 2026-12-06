package com.g5.scribe.client.mock;
import com.g5.scribe.client.ClinicalStructuringClient;
import com.g5.scribe.dto.ClinicalReport;
import org.springframework.stereotype.Component;
@Component @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="scribe.ai.mode",havingValue="mock",matchIfMissing=true)
public class MockClinicalStructuringClient implements ClinicalStructuringClient {
 public ClinicalReport reformulate(String text,ClinicalReport draft,String section,java.util.List<com.g5.scribe.dto.RewriteOption> options){return draft;}
 public ClinicalReport structure(String text) {
  return new ClinicalReport("Consultation fictive - a preciser",text,"A completer par le medecin","A completer par le medecin");
 }
}