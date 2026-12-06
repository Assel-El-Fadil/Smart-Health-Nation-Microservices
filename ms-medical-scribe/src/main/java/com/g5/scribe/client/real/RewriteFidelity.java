package com.g5.scribe.client.real;
import com.g5.scribe.exception.AiException;
import org.springframework.http.HttpStatus;
import java.util.*;
import java.util.regex.Pattern;
import java.math.BigDecimal;
import java.text.Normalizer;
/** Conservative mechanical safeguards, not a complete clinical semantic validator. */
final class RewriteFidelity {
 private RewriteFidelity(){}
 private static final Pattern NUMBERS=Pattern.compile("(?<![\\p{L}\\d])\\d+(?:[.,]\\d+)?");
 private static final Pattern NEGATIVE=Pattern.compile("\\b(pas|sans|absence|aucun[a-z]*|non|nie|ni)\\b");
 private static final Pattern UNCERTAIN=Pattern.compile("hypothes|suspicion|suspect|possible|probable|evoqu|peut.etre|a confirmer|non confirm|incertain");
 private static final Pattern QUANTITIES=Pattern.compile("(?<![\\p{L}\\d])(\\d+(?:[.,]\\d+)?)\\s*(mmhg|bpm|/\\s*min|jours?|j\\b|heures?|h\\b|semaines?|mois|ans?|°\\s*c|degres?\\s*(?:c|celsius)|%|mg|mcg|µg|ml|g\\b|l\\b)");
 private static Set<String> quantities(String text){var result=new HashSet<String>();var matcher=QUANTITIES.matcher(normalized(text));while(matcher.find()){
  String unit=matcher.group(2).replaceAll("\\s","");
  if(unit.matches("jours?|j"))unit="jour";else if(unit.matches("heures?|h"))unit="heure";else if(unit.startsWith("semaine"))unit="semaine";else if(unit.matches("ans?"))unit="an";else if(unit.equals("bpm")||unit.equals("/min"))unit="/min";else if(unit.startsWith("°")||unit.startsWith("degre"))unit="celsius";else if(unit.equals("µg"))unit="mcg";
  result.add(new BigDecimal(matcher.group(1).replace(',','.')).stripTrailingZeros().toPlainString()+":"+unit);
 }return result;}
 static void requirePreserved(String original,String proposal){
  String before=normalized(original),after=normalized(proposal);
  boolean unsafe=!numbers(original).equals(numbers(proposal)) || !quantities(proposal).containsAll(quantities(original)) || (NEGATIVE.matcher(before).find()&&!NEGATIVE.matcher(after).find()) || (UNCERTAIN.matcher(before).find()&&!UNCERTAIN.matcher(after).find());
  if(before.contains("allerg")&&(before.contains("non verifi")||before.contains("pas verifi")||before.contains("a verifier")))unsafe|=!(after.contains("non verifi")||after.contains("pas verifi")||after.contains("a verifier")||after.contains("inconnu"));
  if(unsafe)throw new AiException(HttpStatus.BAD_GATEWAY,"AI_REWRITE_FIDELITY","La proposition a été écartée : des valeurs ou des réserves cliniques n'ont pas été conservées. Votre texte reste inchangé. Réessayez avec une rubrique plus courte.");
 }
 private static Set<String> numbers(String text){var result=new HashSet<String>();var matcher=NUMBERS.matcher(text);while(matcher.find())result.add(new BigDecimal(matcher.group().replace(',','.')).stripTrailingZeros().toPlainString());return result;}
 private static String normalized(String value){return Normalizer.normalize(value,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);}
}
