package com.g5.scribe.client.real;
import com.g5.scribe.config.AiProperties;
import com.g5.scribe.exception.AiException;
import com.fasterxml.jackson.databind.*;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.*;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
@Component @ConditionalOnProperty(name="scribe.ai.mode",havingValue="real")
public class GroqTransport {
 private final RestClient client; private final AiProperties config; private final ObjectMapper mapper;
 public GroqTransport(AiProperties config,ObjectMapper mapper){
  this.config=config;this.mapper=mapper;
  var f=new SimpleClientHttpRequestFactory();f.setConnectTimeout(Math.min(10000,config.getTimeoutSeconds()*1000));f.setReadTimeout(config.getTimeoutSeconds()*1000);
  client=RestClient.builder().baseUrl(config.getBaseUrl()).requestFactory(f).defaultHeader(HttpHeaders.AUTHORIZATION,"Bearer "+config.getApiKey()).build();
 }
 public JsonNode post(String path,MediaType type,Object body){
  for(int attempt=1;attempt<=config.getMaxAttempts();attempt++){
   try{
    // Never expose provider bodies, URLs, headers or exception messages to clients/logs.
    String raw=client.post().uri(path).contentType(type).body(body).retrieve().body(String.class);
    if(raw==null||raw.isBlank()||raw.length()>1000000)throw invalid();
    try{return mapper.readTree(raw);}catch(Exception e){throw invalid();}
   }catch(RestClientResponseException e){
    int status=e.getStatusCode().value();boolean retry=status==429||status>=500;
    if(retry&&attempt<config.getMaxAttempts()){backoff(attempt);continue;}
    throw switch(status){
     case 400,422 -> new AiException(HttpStatus.BAD_REQUEST,"AI_INVALID_AUDIO_OR_REQUEST","Groq refuse le format audio ou la requete. Verifiez la dictee.");
          case 401 -> new AiException(HttpStatus.BAD_GATEWAY,"AI_AUTH","Le service IA refuse la clé configurée. Faites vérifier sa validité avant de réessayer.");
     case 403 -> new AiException(HttpStatus.BAD_GATEWAY,"AI_PERMISSION","Le compte IA n'autorise pas l'accès à ce modèle. Faites vérifier les permissions.");
     case 413 -> new AiException(HttpStatus.PAYLOAD_TOO_LARGE,"AI_TOO_LARGE","Le fichier audio depasse la limite Groq.");
     case 429 -> new AiException(HttpStatus.TOO_MANY_REQUESTS,"AI_RATE_LIMIT","Quota Groq atteint. Reessayez plus tard.");
     default -> new AiException(HttpStatus.BAD_GATEWAY,"AI_UNAVAILABLE","Groq est temporairement indisponible. Reessayez.");
    };
   }catch(ResourceAccessException e){
    if(attempt<config.getMaxAttempts()){backoff(attempt);continue;}
    throw new AiException(HttpStatus.GATEWAY_TIMEOUT,"AI_TIMEOUT","Delai Groq depasse ou connexion impossible. Reessayez.");
      }catch(RestClientException e){
    boolean timeout=false;for(Throwable cause=e;cause!=null;cause=cause.getCause())if(cause instanceof java.io.InterruptedIOException||cause instanceof java.net.http.HttpTimeoutException)timeout=true;
    if(timeout){if(attempt<config.getMaxAttempts()){backoff(attempt);continue;}throw new AiException(HttpStatus.GATEWAY_TIMEOUT,"AI_TIMEOUT","Delai Groq depasse. Reessayez.");}
    throw invalid();
   }
  }
  throw invalid();
 }
 public static AiException invalid(){return new AiException(HttpStatus.BAD_GATEWAY,"AI_INVALID_RESPONSE","La reponse IA est vide ou inexploitable. Aucun resultat fictif ne la remplace.");}
 private void backoff(int attempt){try{Thread.sleep((long)config.getBackoffMillis()*attempt);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new AiException(HttpStatus.SERVICE_UNAVAILABLE,"AI_INTERRUPTED","Traitement IA interrompu");}}
}