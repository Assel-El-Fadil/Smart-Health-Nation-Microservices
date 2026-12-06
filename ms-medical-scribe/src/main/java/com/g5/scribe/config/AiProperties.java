package com.g5.scribe.config;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
@Component @ConfigurationProperties("scribe.ai")
public class AiProperties {
 private String mode="mock",baseUrl="https://api.groq.com/openai/v1",apiKey="",speechModel="whisper-large-v3",reportModel="openai/gpt-oss-120b";
 private int timeoutSeconds=60,maxAttempts=2,backoffMillis=500,maxAudioSeconds=1800; private long maxAudioBytes=20*1024*1024;
 public String getMode(){return mode;} public void setMode(String v){mode=v;}
 public String getBaseUrl(){return baseUrl;} public void setBaseUrl(String v){baseUrl=v;}
 public String getApiKey(){return apiKey;} public void setApiKey(String v){apiKey=normalizeApiKey(v);}
 public String getSpeechModel(){return speechModel;} public void setSpeechModel(String v){speechModel=v;}
 public String getReportModel(){return reportModel;} public void setReportModel(String v){reportModel=v;}
 public int getTimeoutSeconds(){return timeoutSeconds;} public void setTimeoutSeconds(int v){timeoutSeconds=v;}
 public int getMaxAttempts(){return maxAttempts;} public void setMaxAttempts(int v){maxAttempts=v;}
 public int getBackoffMillis(){return backoffMillis;} public void setBackoffMillis(int v){backoffMillis=v;}
 public long getMaxAudioBytes(){return maxAudioBytes;} public void setMaxAudioBytes(long v){maxAudioBytes=v;}
 public int getMaxAudioSeconds(){return maxAudioSeconds;} public void setMaxAudioSeconds(int v){maxAudioSeconds=v;}
 public static String normalizeApiKey(String value){
  if(value==null)return "";String key=value.strip();
  for(int i=0;i<2;i++){if(key.length()>1&&((key.startsWith("\"")&&key.endsWith("\""))||(key.startsWith("'")&&key.endsWith("'"))))key=key.substring(1,key.length()-1).strip();key=key.replaceFirst("(?i)^Bearer\\s+","").strip();}
  return key;
 }
 @jakarta.annotation.PostConstruct public void validate(){
  if(!mode.equals("mock")&&!mode.equals("real"))throw new IllegalStateException("SCRIBE_AI_MODE doit etre mock ou real");
  if(mode.equals("real")&&apiKey.chars().anyMatch(Character::isWhitespace))throw new IllegalStateException("La cle Groq contient du texte ou des espaces internes. Collez uniquement la cle dans l invite masquee.");
  if(mode.equals("real")&&apiKey.isBlank())throw new IllegalStateException("Mode reel : GROQ_API_KEY doit etre configuree localement");
  if(!baseUrl.startsWith("https://")&&!baseUrl.startsWith("http://127.0.0.1:")&&!baseUrl.startsWith("http://localhost:"))throw new IllegalStateException("URL IA HTTPS obligatoire hors tests loopback");
  if(maxAttempts<1||maxAttempts>3||timeoutSeconds<1||timeoutSeconds>120||backoffMillis<0||backoffMillis>5000||maxAudioBytes<1||maxAudioBytes>20*1024*1024||maxAudioSeconds<1||maxAudioSeconds>1800)throw new IllegalStateException("Limites IA invalides");
 }
}