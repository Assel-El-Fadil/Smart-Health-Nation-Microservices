import com.g5.scribe.client.real.*;
import com.g5.scribe.config.AiProperties;
import com.g5.scribe.dto.*;
import com.g5.scribe.exception.AiException;
import com.fasterxml.jackson.databind.*;
import jakarta.validation.Validation;
import java.util.*;
import java.nio.file.*;
/** Real provider evaluation on explicitly synthetic data; never prints credentials. */
public class AiQualityCheck {
 public static void main(String[] args)throws Exception{
  if(System.getenv("GROQ_API_KEY")==null||System.getenv("GROQ_API_KEY").isBlank()){System.out.println("QUALITY_KEY_REQUIRED");System.exit(2);}
  var config=new AiProperties();config.setMode("real");config.setApiKey(System.getenv("GROQ_API_KEY"));config.setBaseUrl("https://api.groq.com/openai/v1");config.validate();
  var mapper=new ObjectMapper();var results=new ArrayList<Map<String,Object>>();
  try(var factory=Validation.buildDefaultValidatorFactory()){
   var client=new GroqClinicalStructuringClient(new GroqTransport(config,mapper),config,mapper,factory.getValidator());
   var source=new ClinicalReport("Toux sèche.","toux seche depuis 3 jours fatigue fatigue. pas de dyspnee. peut etre viral mais non confirme.","temperature 38,1 °C. tension 120/80 mmHg. coeur 84/min. saturation 98 %.","Non précisé","Repos et hydratation.","Surveillance dans 48 à 72 heures.","Allergies non vérifiées.","Non précisé","Aucun examen effectué.");
   for(String section:List.of("histoire_clinique","examen_observations")){
    long begin=System.nanoTime();
    try{
     var proposal=client.reformulate("Cette ancienne dictée ne doit pas être transmise.",source,section,List.of(RewriteOption.IMPROVE_WRITING,RewriteOption.FIX_TERMINOLOGY_GRAMMAR));
     boolean changed=!mapper.valueToTree(source).path(section).asText().equals(mapper.valueToTree(proposal).path(section).asText());
     var entry=new LinkedHashMap<String,Object>();entry.put("section",section);entry.put("status","PASS_FORMAT_AND_MECHANICAL_FIDELITY");entry.put("changed",changed);entry.put("elapsedMs",(System.nanoTime()-begin)/1000000);entry.put("current",source);entry.put("proposed",proposal);results.add(entry);
     System.out.println("QUALITY_SECTION="+section+" STATUS=PASS_FORMAT_AND_MECHANICAL_FIDELITY CHANGED="+changed+" ELAPSED_MS="+entry.get("elapsedMs"));
    }catch(AiException e){results.add(Map.of("section",section,"status",e.code));System.out.println("QUALITY_SECTION="+section+" STATUS="+e.code);}
   }
   var absent=client.reformulate("Fictif",source,"evaluation_diagnostic",List.of(RewriteOption.IMPROVE_WRITING));if(!absent.equals(source))throw new IllegalStateException("Missing section changed");
   Files.createDirectories(Path.of("target"));Files.writeString(Path.of("target/ai-quality-real.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsString(results));
   System.out.println("QUALITY_REVIEW=target/ai-quality-real.json ; relecture humaine des deux versions requise");
   if(results.stream().anyMatch(r->!"PASS_FORMAT_AND_MECHANICAL_FIDELITY".equals(r.get("status"))))System.exit(3);
  }catch(AiException e){System.out.println("QUALITY_ERROR="+e.code);System.exit(4);}catch(Exception e){System.out.println("QUALITY_CHECK_FAILED_WITHOUT_SENSITIVE_DETAILS");System.exit(5);}
 }
}