package com.g5.scribe;
import com.g5.scribe.client.real.*;
import com.g5.scribe.config.AiProperties;
import com.g5.scribe.exception.AiException;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;
class GroqClientsTest {
 HttpServer server;AiProperties config;ObjectMapper mapper=new ObjectMapper();GroqTransport transport;
 Queue<Reply> replies=new ConcurrentLinkedQueue<>();AtomicInteger calls=new AtomicInteger();String requestBody,requestPath,authorization,contentType;
 record Reply(int status,String body,int delay){}
 @BeforeEach void setup() throws Exception {
  server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.setExecutor(Executors.newCachedThreadPool(r->{Thread t=new Thread(r);t.setDaemon(true);return t;}));
  server.createContext("/",exchange->{
   calls.incrementAndGet();requestBody=new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);requestPath=exchange.getRequestURI().getPath();authorization=exchange.getRequestHeaders().getFirst("Authorization");contentType=exchange.getRequestHeaders().getFirst("Content-Type");
   Reply reply=replies.poll();if(reply==null)reply=new Reply(500,"{}",0);
   try{Thread.sleep(reply.delay());exchange.getResponseHeaders().set("Content-Type","application/json");byte[] bytes=reply.body().getBytes(StandardCharsets.UTF_8);exchange.sendResponseHeaders(reply.status(),bytes.length);exchange.getResponseBody().write(bytes);}catch(Exception ignored){}finally{exchange.close();}
  });server.start();config=new AiProperties();config.setMode("real");config.setApiKey("fake-unit-test-key");config.setBaseUrl("http://127.0.0.1:"+server.getAddress().getPort());config.setBackoffMillis(0);config.setTimeoutSeconds(1);transport=new GroqTransport(config,mapper);
 }
 @Test void normalizesCopiedKeyAndPreservesGroqBasePath(){
  config.setApiKey("  Bearer \"fake-unit-test-key\"  ");
  config.setBaseUrl("http://127.0.0.1:"+server.getAddress().getPort()+"/openai/v1");
  transport=new GroqTransport(config,mapper);
  reply(200,"{\"text\":\"Dictee fictive\"}");
  assertThat(transcribe()).isEqualTo("Dictee fictive");
  assertThat(requestPath).isEqualTo("/openai/v1/audio/transcriptions");
  assertThat(authorization).isEqualTo("Bearer fake-unit-test-key");
 }
 @Test void rejectsInternalWhitespaceWithoutEchoingKey(){
  config.setApiKey("fake secret key");
  assertThatThrownBy(config::validate).isInstanceOf(IllegalStateException.class).hasMessageNotContaining("fake secret key");
 }
 @AfterEach void close(){server.stop(0);}
 void reply(int status,String body){replies.add(new Reply(status,body,0));}
 GroqSpeechToTextClient stt(){return new GroqSpeechToTextClient(transport,config);}
 String transcribe(){return stt().transcribe(new byte[]{26,69,-33,-93,1},"audio/webm");}
 @Test void sendsRealMultipartContract(){reply(200,"{\"text\":\"Patient fictif avec une toux\"}");assertThat(transcribe()).contains("Patient fictif");assertThat(requestPath).isEqualTo("/audio/transcriptions");assertThat(requestBody).contains("whisper-large-v3","name=\"file\"","dictee.webm","name=\"language\"","fr","name=\"response_format\"");assertThat(contentType).startsWith("multipart/form-data");assertThat(authorization).isEqualTo("Bearer fake-unit-test-key");}
 @Test void authenticationIsNotRetriedOrLeaked(){reply(401,"{\"error\":\"fake-unit-test-key secret provider body\"}");assertThatThrownBy(this::transcribe).isInstanceOf(AiException.class).hasMessageContaining("clé").hasMessageNotContaining("fake-unit-test-key").hasMessageNotContaining("provider body");assertThat(calls.get()).isEqualTo(1);}
 @Test void rateLimitRetriedWithinBound(){reply(429,"{}");reply(200,"{\"text\":\"Dictee fictive\"}");assertThat(transcribe()).isEqualTo("Dictee fictive");assertThat(calls.get()).isEqualTo(2);}
 @Test void exhaustedRateLimitIsVisible(){reply(429,"{}");reply(429,"{}");assertThatThrownBy(this::transcribe).isInstanceOfSatisfying(AiException.class,e->assertThat(e.status.value()).isEqualTo(429));assertThat(calls.get()).isEqualTo(2);}
 @Test void serverFailureHasBoundedRetries(){reply(503,"{}");reply(503,"{}");assertThatThrownBy(this::transcribe).isInstanceOfSatisfying(AiException.class,e->assertThat(e.code).isEqualTo("AI_UNAVAILABLE"));assertThat(calls.get()).isEqualTo(2);}
 @Test void invalidRequestIsNotRetried(){reply(400,"{}");assertThatThrownBy(this::transcribe).isInstanceOfSatisfying(AiException.class,e->assertThat(e.status.value()).isEqualTo(400));assertThat(calls.get()).isEqualTo(1);}
 @Test void timeoutIsSanitized(){config.setMaxAttempts(1);replies.add(new Reply(200,"{}",1600));assertThatThrownBy(this::transcribe).isInstanceOfSatisfying(AiException.class,e->assertThat(e.code).isEqualTo("AI_TIMEOUT"));}
 @Test void emptyTranscriptionIsRejected(){reply(200,"{\"text\":\"\"}");assertThatThrownBy(this::transcribe).isInstanceOf(AiException.class);}
 @Test void malformedProviderJsonIsRejected(){reply(200,"not json");assertThatThrownBy(this::transcribe).isInstanceOf(AiException.class);}
 GroqClinicalStructuringClient structurer(){return new GroqClinicalStructuringClient(transport,config,mapper,Validation.buildDefaultValidatorFactory().getValidator());}
 void reportReply(Map<String,Object> report,String finish) throws Exception {reply(200,mapper.writeValueAsString(Map.of("choices",List.of(Map.of("finish_reason",finish,"message",Map.of("content",mapper.writeValueAsString(report)))))));}
 Map<String,Object> report(){var r=new LinkedHashMap<String,Object>();GroqClinicalStructuringClient.FIELDS.forEach(k->r.put(k,"Non précisé"));r.put("motif_consultation","Toux fictive");return r;}
 @Test void structuredOutputUsesStrictSchemaAndOnlyTranscription() throws Exception {
  reportReply(report(),"stop");assertThat(structurer().structure("Patient fictif de 42 ans avec toux").motif()).isEqualTo("Toux fictive");
  var json=mapper.readTree(requestBody);assertThat(json.path("model").asText()).isEqualTo("openai/gpt-oss-120b");assertThat(json.at("/response_format/type").asText()).isEqualTo("json_schema");assertThat(json.at("/response_format/json_schema/strict").asBoolean()).isTrue();assertThat(json.at("/response_format/json_schema/schema/additionalProperties").asBoolean()).isFalse();assertThat(json.at("/response_format/json_schema/schema/required").size()).isEqualTo(9);assertThat(requestBody).doesNotContain("INS-FICTIF");assertThat(requestPath).isEqualTo("/chat/completions");
 }
 @Test void missingFieldRejected() throws Exception {var r=report();r.remove("histoire_clinique");reportReply(r,"stop");assertThatThrownBy(()->structurer().structure("Fictif")).isInstanceOf(AiException.class);}
 @Test void extraFieldRejected() throws Exception {var r=report();r.put("unexpected","x");reportReply(r,"stop");assertThatThrownBy(()->structurer().structure("Fictif")).isInstanceOf(AiException.class);}
 @Test void wrongFieldTypeRejected() throws Exception {var r=report();r.put("traitement_conduite",42);reportReply(r,"stop");assertThatThrownBy(()->structurer().structure("Fictif")).isInstanceOf(AiException.class);}
 @Test void truncatedGenerationRejected() throws Exception {reportReply(report(),"length");assertThatThrownBy(()->structurer().structure("Fictif")).isInstanceOf(AiException.class);}
  @Test void reformulationPreservesUnselectedSectionsAndExplicitAbsence() throws Exception {
  var original=mapper.convertValue(report(),com.g5.scribe.dto.ClinicalReport.class);var rewritten=report();rewritten.put("motif_consultation","Consultation pour toux fictive");reportReply(Map.of("motif_consultation",rewritten.get("motif_consultation")),"stop");
  var result=structurer().reformulate("Toux fictive sans traitement dicté",original,"motif_consultation");assertThat(result.motif()).isEqualTo("Consultation pour toux fictive");assertThat(result.plan()).isEqualTo("Non précisé");assertThat(requestBody).contains("brouillon_medecin","rubrique_a_reformuler");
 }
 @Test void trailingJsonTokensAreRejected() throws Exception {
  var message=Map.of("content",mapper.writeValueAsString(report())+" {}");var choice=Map.of("finish_reason","stop","message",message);
  reply(200,mapper.writeValueAsString(Map.of("choices",List.of(choice))));assertThatThrownBy(()->structurer().structure("Fictif")).isInstanceOf(AiException.class);
 } @Test void fullRewriteCannotInventAnUnspecifiedClinicalResult() throws Exception {
  var original=mapper.convertValue(report(),com.g5.scribe.dto.ClinicalReport.class);var invented=report();invented.put("evaluation_diagnostic","Diagnostic inventé");invented.put("traitement_conduite","Médicament inventé");invented.put("antecedents_allergies","Aucune allergie");reportReply(invented,"stop");
  var result=structurer().reformulate("Toux fictive, aucune autre information fournie",original,null);
  assertThat(result.evaluation()).isEqualTo("Non précisé");assertThat(result.plan()).isEqualTo("Non précisé");assertThat(result.antecedents()).isEqualTo("Non précisé");
 }
 @Test void rewriteStyleIsSentToTheModel() throws Exception {
  var original=mapper.convertValue(report(),com.g5.scribe.dto.ClinicalReport.class);reportReply(report(),"stop");structurer().reformulate("Toux fictive",original,null,com.g5.scribe.dto.RewriteStyle.CONCISE);assertThat(requestBody).contains("plus concis","brouillon_medecin");
 }
 @Test void forbiddenModelIsNotRetried() {
  reply(403,"{}");assertThatThrownBy(this::transcribe).isInstanceOfSatisfying(AiException.class,e->assertThat(e.code).isEqualTo("AI_PERMISSION"));assertThat(calls.get()).isEqualTo(1);
 }
 @Test void missingInformationRemainsUnspecifiedWithEitherFrenchLabel() throws Exception {
  var source=report();source.put("evaluation_diagnostic","Non renseigné");var original=mapper.convertValue(source,com.g5.scribe.dto.ClinicalReport.class);var invented=report();invented.put("evaluation_diagnostic","Examen normal inventé");reportReply(invented,"stop");
  assertThat(structurer().reformulate("Cas fictif",original,null).evaluation()).isEqualTo("Non renseigné");
 }
 @Test void missingRealKeyFailsClosed(){config.setApiKey("");assertThatThrownBy(config::validate).isInstanceOf(IllegalStateException.class).hasMessageContaining("GROQ_API_KEY");}

 @Test void combinesRewriteInstructionsInOneProviderRequest() throws Exception {
  var original=mapper.convertValue(report(),com.g5.scribe.dto.ClinicalReport.class);reportReply(report(),"stop");
  structurer().reformulate("Fictif",original,null,List.of(com.g5.scribe.dto.RewriteOption.IMPROVE_WRITING,com.g5.scribe.dto.RewriteOption.MAKE_CONCISE,com.g5.scribe.dto.RewriteOption.FIX_TERMINOLOGY_GRAMMAR));
  assertThat(requestBody).contains("fluidité","plus concis","terminologie");assertThat(calls.get()).isEqualTo(1);
 }
 @Test void refusesContradictoryRewriteBeforeContactingProvider(){
  var original=mapper.convertValue(report(),com.g5.scribe.dto.ClinicalReport.class);
  assertThatThrownBy(()->structurer().reformulate("Fictif",original,null,List.of(com.g5.scribe.dto.RewriteOption.MAKE_CONCISE,com.g5.scribe.dto.RewriteOption.EXPAND_WORDING))).isInstanceOf(com.g5.scribe.exception.ScribeException.class);assertThat(calls.get()).isZero();
 }
 @Test void acceptsAllBusinessFieldAliasesAndWritesExistingCanonicalContract() throws Exception {
  var values=new LinkedHashMap<String,String>();com.g5.scribe.dto.ReportFieldMapping.BUSINESS_TO_STORAGE.keySet().forEach(k->values.put(k,"Fait fictif : "+k));
  var report=mapper.readValue(mapper.writeValueAsString(values),com.g5.scribe.dto.ClinicalReport.class);var output=mapper.valueToTree(report);
  com.g5.scribe.dto.ReportFieldMapping.BUSINESS_TO_STORAGE.forEach((business,storage)->assertThat(output.path(storage).asText()).isEqualTo(values.get(business)));
 }

 @Test void partialRewriteHasOneFieldSchemaAndNeverReceivesOldTranscription()throws Exception{
  var original=mapper.convertValue(report(),com.g5.scribe.dto.ClinicalReport.class);reportReply(Map.of("motif_consultation","Consultation pour toux"),"stop");
  structurer().reformulate("ANCIEN_TEXTE_A_NE_PAS_REINTRODUIRE",original,"motif_consultation");
  var json=mapper.readTree(requestBody);assertThat(json.at("/response_format/json_schema/schema/required").size()).isEqualTo(1);assertThat(requestBody).doesNotContain("ANCIEN_TEXTE_A_NE_PAS_REINTRODUIRE","INS-FICTIF");
  var source=mapper.readTree(json.at("/messages/1/content").asText());assertThat(source.path("brouillon_medecin").size()).isEqualTo(1);assertThat(source.has("transcription")).isFalse();
 }
 @Test void missingSectionReturnsUnchangedWithoutProviderCall(){
  var original=mapper.convertValue(report(),com.g5.scribe.dto.ClinicalReport.class);assertThat(structurer().reformulate("Fictif",original,"evaluation_diagnostic")).isEqualTo(original);assertThat(calls.get()).isZero();
 }
 @Test void partialRewriteRejectsFieldsOutsideSelectedScope()throws Exception{
  var original=mapper.convertValue(report(),com.g5.scribe.dto.ClinicalReport.class);reportReply(report(),"stop");assertThatThrownBy(()->structurer().reformulate("Fictif",original,"motif_consultation")).isInstanceOf(AiException.class);
 }
 @Test void alteredClinicalNumbersAreRejectedWithoutChangingOriginal()throws Exception{
  var source=report();source.put("examen_observations","Température 38,1 °C. PA 120/80. SpO2 98 %.");var original=mapper.convertValue(source,com.g5.scribe.dto.ClinicalReport.class);
  reportReply(Map.of("examen_observations","Température 38,2 °C. PA 120/80. SpO2 98 %."),"stop");
  assertThatThrownBy(()->structurer().reformulate("Fictif",original,"examen_observations")).isInstanceOfSatisfying(AiException.class,e->assertThat(e.code).isEqualTo("AI_REWRITE_FIDELITY"));assertThat(original.observations()).contains("38,1");
 }
 @Test void lossesOfNegationUncertaintyAndAllergyVerificationAreRejected()throws Exception{
  for(var pair:List.of(new String[]{"Pas de dyspnée.","Dyspnée présente."},new String[]{"Hypothèse virale.","Infection virale confirmée."},new String[]{"Allergies non vérifiées.","Aucune allergie."})){
   var source=report();source.put("histoire_clinique",pair[0]);var original=mapper.convertValue(source,com.g5.scribe.dto.ClinicalReport.class);reportReply(Map.of("histoire_clinique",pair[1]),"stop");
   assertThatThrownBy(()->structurer().reformulate("Fictif",original,"histoire_clinique")).isInstanceOfSatisfying(AiException.class,e->assertThat(e.code).isEqualTo("AI_REWRITE_FIDELITY"));
  }
 }
 @Test void faithfulRewriteAcceptsFrenchDecimalAndRetainsNegativeAndHypothesis()throws Exception{
  var source=report();source.put("histoire_clinique","Toux 3 jours. Température 38,1 °C. Pas de dyspnée. Hypothèse virale.");var original=mapper.convertValue(source,com.g5.scribe.dto.ClinicalReport.class);
  reportReply(Map.of("histoire_clinique","Toux évoluant depuis 3 jours avec une température de 38.1 °C, sans dyspnée. Une origine virale est évoquée."),"stop");
  assertThat(structurer().reformulate("Fictif",original,"histoire_clinique").histoire()).contains("évoluant","38.1","sans dyspnée","évoquée");
 }
 @Test void rewrittenDurationCannotChangeDaysIntoMonths()throws Exception{
  var source=report();source.put("histoire_clinique","Toux depuis 3 jours.");var original=mapper.convertValue(source,com.g5.scribe.dto.ClinicalReport.class);reportReply(Map.of("histoire_clinique","Toux évoluant depuis 3 mois."),"stop");
  assertThatThrownBy(()->structurer().reformulate("Fictif",original,"histoire_clinique")).isInstanceOfSatisfying(AiException.class,e->assertThat(e.code).isEqualTo("AI_REWRITE_FIDELITY"));
 }
}