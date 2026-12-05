package com.g5.scribe.client.real;
import com.g5.scribe.client.SpeechToTextClient;
import com.g5.scribe.config.AiProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.util.LinkedMultiValueMap;
@Component @ConditionalOnProperty(name="scribe.ai.mode",havingValue="real")
public class GroqSpeechToTextClient implements SpeechToTextClient {
 private final GroqTransport transport; private final AiProperties config;
 public GroqSpeechToTextClient(GroqTransport transport,AiProperties config){this.transport=transport;this.config=config;}
 public String transcribe(byte[] audio,String contentType){
  String mime=contentType.split(";")[0];String ext=switch(mime){case "audio/wav","audio/x-wav"->"wav";case "audio/ogg"->"ogg";case "audio/mp4"->"mp4";case "audio/mpeg"->"mp3";default->"webm";};
  var file=new ByteArrayResource(audio){public String getFilename(){return "dictee."+ext;}};
  var headers=new HttpHeaders();headers.setContentType(MediaType.parseMediaType(mime));
  var body=new LinkedMultiValueMap<String,Object>();body.add("file",new HttpEntity<>(file,headers));body.add("model",config.getSpeechModel());body.add("language","fr");body.add("response_format","json");
  var result=transport.post("/audio/transcriptions",MediaType.MULTIPART_FORM_DATA,body);var text=result.path("text");
  if(!text.isTextual()||text.asText().isBlank()||text.asText().length()>50000)throw GroqTransport.invalid();return text.asText();
 }
}