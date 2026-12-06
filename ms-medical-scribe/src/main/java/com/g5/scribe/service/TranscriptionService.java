package com.g5.scribe.service;
import com.g5.scribe.client.SpeechToTextClient;
import com.g5.scribe.config.AiProperties;
import com.g5.scribe.exception.*;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;
import java.util.Set;
@Service
public class TranscriptionService {
 private final SpeechToTextClient client;private final AiProperties config;
 public TranscriptionService(SpeechToTextClient client,AiProperties config){this.client=client;this.config=config;}
 public void check(MultipartFile audio,Double duration){
  String type=audio.getContentType();
  if(audio.isEmpty())throw new ScribeException(HttpStatus.BAD_REQUEST,"L'enregistrement est vide");
  if(audio.getSize()>config.getMaxAudioBytes())throw new ScribeException(HttpStatus.PAYLOAD_TOO_LARGE,"Audio trop volumineux (20 Mo maximum)");
  if(type==null||!Set.of("audio/webm","audio/ogg","audio/wav","audio/x-wav","audio/mpeg","audio/mp4").contains(type.split(";")[0]))throw new ScribeException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,"Format audio non pris en charge");
  if(duration!=null&&(!Double.isFinite(duration)||duration<0.01||duration>config.getMaxAudioSeconds()))throw new ScribeException(HttpStatus.BAD_REQUEST,"Duree audio invalide ou superieure a la limite");
  if(config.getMode().equals("real")){
   if(duration==null)throw new ScribeException(HttpStatus.BAD_REQUEST,"La duree de la dictee est obligatoire");
   try{
    byte[] b=audio.getBytes();String mime=type.split(";")[0];
    boolean valid=switch(mime){
     case "audio/webm" -> b.length>4&&(b[0]&255)==0x1a&&(b[1]&255)==0x45&&(b[2]&255)==0xdf&&(b[3]&255)==0xa3;
     case "audio/ogg" -> matches(b,0,"OggS");
     case "audio/wav","audio/x-wav" -> matches(b,0,"RIFF")&&matches(b,8,"WAVE");
     case "audio/mp4" -> matches(b,4,"ftyp");
     case "audio/mpeg" -> matches(b,0,"ID3")||b.length>2&&(b[0]&255)==255&&(b[1]&224)==224;
     default -> false;
    };
    if(!valid)throw new ScribeException(HttpStatus.BAD_REQUEST,"Le contenu ne correspond pas a un fichier audio reconnu");
   }catch(java.io.IOException e){throw new ScribeException(HttpStatus.BAD_REQUEST,"Fichier audio illisible");}
  }
 }
 private boolean matches(byte[] b,int offset,String s){if(b.length<offset+s.length())return false;for(int i=0;i<s.length();i++)if(b[offset+i]!=(byte)s.charAt(i))return false;return true;}
 public String transcribe(MultipartFile audio){
  try{return client.transcribe(audio.getBytes(),audio.getContentType());}
  catch(AiException e){throw e;}
  catch(Exception e){throw new AiException(HttpStatus.BAD_GATEWAY,"TRANSCRIPTION_FAILED","Echec de transcription. Reessayez sans perdre le brouillon.");}
 }
}