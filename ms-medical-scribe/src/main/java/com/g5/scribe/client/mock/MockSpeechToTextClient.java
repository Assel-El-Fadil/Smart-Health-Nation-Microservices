package com.g5.scribe.client.mock;
import com.g5.scribe.client.SpeechToTextClient;
import org.springframework.stereotype.Component;
@Component @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="scribe.ai.mode",havingValue="mock",matchIfMissing=true)
public class MockSpeechToTextClient implements SpeechToTextClient {
 public String transcribe(byte[] audio,String contentType) {
  return "DEMONSTRATION FICTIVE : consultation de suivi. Le patient fictif rapporte une fatigue depuis trois jours. Evaluation et plan a completer par le medecin. Cette transcription est simulee et ne provient pas de l'audio.";
 }
}