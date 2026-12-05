package com.g5.scribe.controller;
import com.g5.scribe.config.AiProperties;
import com.g5.scribe.dto.*;
import com.g5.scribe.service.ConsultationAccess;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/v1/scribe")
public class ScribeContextController {
 private final AiProperties ai;private final ConsultationAccess access;
 public ScribeContextController(AiProperties ai,ConsultationAccess access){this.ai=ai;this.access=access;}
 @GetMapping("/configuration") public Map<String,Object> configuration(){
  var config=new LinkedHashMap<String,Object>();config.put("workflowVersion",3);config.put("reportSections",9);config.put("features",Map.of("pdf",true,"reformulate",true,"recordingReplacement",true,"rewriteStyles",true,"templates",true,"fictitiousOnly",true,"rewriteMultipleOptions",true));
  config.put("aiMode",ai.getMode());config.put("g4Mode","mock");config.put("speechModel",ai.getSpeechModel());config.put("reportModel",ai.getReportModel());config.put("maxAudioBytes",ai.getMaxAudioBytes());config.put("maxAudioSeconds",ai.getMaxAudioSeconds());config.put("requestTimeoutMs",(ai.getTimeoutSeconds()*ai.getMaxAttempts()+15)*1000);return config;
 }
 @GetMapping("/consultations") public List<ConsultationContext> consultations(){return access.authorized();}
}