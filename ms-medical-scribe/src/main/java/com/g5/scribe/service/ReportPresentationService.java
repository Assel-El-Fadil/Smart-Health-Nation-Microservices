package com.g5.scribe.service;
import com.g5.scribe.dto.*;
import org.springframework.stereotype.Service;
import java.util.*;
@Service
public class ReportPresentationService {
 public record Section(String title,String content){}
 public List<Section> sections(ClinicalReport r,ReportTemplate template){
  var values=new LinkedHashMap<String,String>();values.put("Motif de consultation",r.motif());values.put("Histoire de la maladie",r.histoire());values.put("Antécédents et allergies",r.antecedents());values.put("Examen clinique",r.observations());values.put("Examens complémentaires",r.examens());values.put("Évaluation et diagnostic",r.evaluation());values.put("Prise en charge et conduite à tenir",r.plan());values.put("Recommandations et suivi",r.suivi());values.put("Conclusion clinique",r.conclusion());
  if(template!=ReportTemplate.SOAP)return values.entrySet().stream().filter(e->e.getKey().equals("Motif de consultation")||e.getKey().equals("Évaluation et diagnostic")||specified(e.getValue())).map(e->new Section(e.getKey(),value(e.getValue()))).toList();
  return List.of(group("S — Informations subjectives",values,"Motif de consultation","Histoire de la maladie","Antécédents et allergies"),group("O — Observations objectives",values,"Examen clinique","Examens complémentaires"),group("A — Évaluation clinique",values,"Évaluation et diagnostic","Conclusion clinique"),group("P — Plan et conduite à tenir",values,"Prise en charge et conduite à tenir","Recommandations et suivi"));
 }
 private Section group(String title,Map<String,String> source,String... keys){String content=Arrays.stream(keys).filter(k->specified(source.get(k))).map(k->k+" : "+source.get(k)).collect(java.util.stream.Collectors.joining("\n\n"));return new Section(title,value(content));}
 private String value(String text){return text==null||text.isBlank()?"Non précisé":text;}
 private boolean specified(String text){return text!=null&&!text.isBlank()&&!text.strip().matches("(?i)Non (précisé|precise|renseigné|renseigne)");}
}