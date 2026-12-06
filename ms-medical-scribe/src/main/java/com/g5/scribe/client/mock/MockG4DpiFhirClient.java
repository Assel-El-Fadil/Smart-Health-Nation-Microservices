package com.g5.scribe.client.mock;
import com.g5.scribe.client.G4DpiFhirClient;
import com.g5.scribe.dto.ClinicalReport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
@Component
public class MockG4DpiFhirClient implements G4DpiFhirClient {
 private final boolean fail;
 public MockG4DpiFhirClient(@Value("${scribe.mock-g4-failure:false}") boolean fail) {this.fail=fail;}
 public void simulatePublication(String id,ClinicalReport report) {
  if(fail) throw new IllegalStateException("Panne G4 simulee");
 }
}