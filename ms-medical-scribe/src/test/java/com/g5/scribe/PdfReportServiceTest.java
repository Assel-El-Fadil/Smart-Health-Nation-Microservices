package com.g5.scribe;
import com.g5.scribe.config.PdfProperties;
import com.g5.scribe.dto.*;
import com.g5.scribe.service.*;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;
import org.apache.pdfbox.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import static org.assertj.core.api.Assertions.*;
class PdfReportServiceTest {
 @TempDir Path temporary;
 final ObjectMapper mapper=new ObjectMapper().findAndRegisterModules();
 final PdfProperties properties=new PdfProperties();
 PdfReportService service(){return new PdfReportService(new ReportPresentationService(),properties,new DefaultResourceLoader());}
 JobResponse job(boolean validated)throws Exception{
  var json=mapper.readTree("""
  {"id":"01234567-89ab-4cde-8fab-0123456789ab","patientIns":"INS-FICTIF-001","encounterId":"CONSULT-FICTIVE-001","doctorInpe":"DOCTOR-OWNER","status":"DRAFT_READY","aiMode":"real","reportTemplate":"CONSULTATION","updatedAt":"2026-12-05T10:30:00Z","consultation":{"patientName":"Amine El Mansouri (fictif)","consultationDate":"2026-12-05T09:00:00Z","establishment":"CHU de demonstration (fictif)","medicalService":"Consultation de démonstration","fictitious":true},"draft":{"motif_consultation":"Toux sèche depuis trois jours.","histoire_clinique":"Fièvre à 38,1 °C. Pas de douleur thoracique.","antecedents_allergies":"Allergies non vérifiées.","examen_observations":"PA 120/80 mmHg. SpO₂ 98 %. Fréquence cardiaque 84/min.","examens_complementaires":"Aucun examen effectué.","evaluation_diagnostic":"Hypothèse virale, non confirmée.","traitement_conduite":"Repos et hydratation.","recommandations_suivi":"Contrôle dans 48 à 72 heures.","conclusion_clinique":"Patient stable lors de l'examen."}}
  """);
  if(validated){((com.fasterxml.jackson.databind.node.ObjectNode)json).put("validatedBy","DOCTOR-VALIDATOR").put("validatedAt","2026-12-05T11:45:00Z").put("status","VALIDATED");}
  return mapper.treeToValue(json,JobResponse.class);
 }
 String text(PDDocument document)throws Exception{return new PDFTextStripper().getText(document);}
 @Test void presentationAndMetadataExcludeProcessDetailsWithoutChangingSource()throws Exception{
  var job=job(false);String before=mapper.writeValueAsString(job);
  try(var pdf=Loader.loadPDF(service().render(job))){
   String text=text(pdf);assertThat(text).contains("Maroc Smart Health Nation","BROUILLON — NON VALIDÉ","Amine El Mansouri","Non renseigné","38,1 °C","SpO₂ 98 %","Hypothèse virale, non confirmée.");
   assertThat(text.toLowerCase(java.util.Locale.ROOT)).doesNotContain("fictif","fictive","démonstration","demonstration","groq","whisper","gpt-oss","intelligence artificielle","medical scribe","dictée partielle",job.id().toLowerCase(java.util.Locale.ROOT));
   assertThat(text).doesNotContain("CR-01234567","DOCTOR-OWNER","DOCTOR-VALIDATOR","Date de validation");
   var info=pdf.getDocumentInformation();assertThat(info.getCreator()).isEqualTo("Maroc Smart Health Nation");assertThat(info.getMetadataKeys()).containsExactlyInAnyOrder("Title","Creator","Subject");assertThat(info.getCOSObject().toString()).doesNotContain(job.id(),"Medical Scribe","Groq");assertThat(pdf.getDocumentCatalog().getMetadata()).isNull();
   for(String title:java.util.List.of("Motif de consultation","Histoire de la maladie","Antécédents et allergies","Examen clinique","Examens complémentaires","Évaluation et diagnostic","Prise en charge et conduite à tenir","Recommandations et suivi","Conclusion clinique"))assertThat(text).contains(title);
   assertThat(pdf.getNumberOfPages()).isEqualTo(1);assertThat(pdf.getPage(0).getMediaBox().getWidth()).isEqualTo(org.apache.pdfbox.pdmodel.common.PDRectangle.A4.getWidth());
   Files.write(Path.of("target/pdf-institutional-draft.pdf"),service().render(job));
   ImageIO.write(new org.apache.pdfbox.rendering.PDFRenderer(pdf).renderImageWithDPI(0,100),"png",Path.of("target/pdf-institutional-draft.png").toFile());
  }
  assertThat(mapper.writeValueAsString(job)).isEqualTo(before);
 }
 @Test void configuredOfficialLogoAndInstitutionAreRenderedAndValidationNameIsNeverInvented()throws Exception{
  Path logo=temporary.resolve("logo-test.png");var image=new BufferedImage(32,32,BufferedImage.TYPE_INT_RGB);var graphics=image.createGraphics();graphics.setColor(new java.awt.Color(10,120,130));graphics.fillRect(0,0,32,32);graphics.dispose();ImageIO.write(image,"png",logo.toFile());
  properties.setLogoPath(logo.toUri().toString());properties.setEstablishment("Établissement de test");properties.setMedicalService("Médecine générale");properties.setProfessionalNames(java.util.Map.of("DOCTOR-VALIDATOR","Dr Claire Martin"));
  try(var draft=Loader.loadPDF(service().render(job(false)))){assertThat(text(draft)).doesNotContain("Dr Claire Martin","Date de validation");}
  try(var pdf=Loader.loadPDF(service().render(job(true)))){
   assertThat(text(pdf)).contains("Établissement de test","Médecine générale","COMPTE RENDU VALIDÉ","Médecin validateur : Dr Claire Martin","05/12/2026 12:45").doesNotContain("BROUILLON","DOCTOR-VALIDATOR");
   boolean embedded=false;for(var name:pdf.getPage(0).getResources().getXObjectNames())embedded|=pdf.getPage(0).getResources().getXObject(name) instanceof PDImageXObject;assertThat(embedded).isTrue();
  }
  properties.setProfessionalNames(java.util.Map.of());try(var pdf=Loader.loadPDF(service().render(job(true)))){assertThat(text(pdf)).contains("Médecin validateur : Non renseigné").doesNotContain("Dr Claire Martin","DOCTOR-VALIDATOR");}
 }
 @Test void clinicalEditsAreKeptVerbatimEvenIfTheyContainWordsAlsoUsedByTestLabels()throws Exception{
  var source=mapper.valueToTree(job(false));((com.fasterxml.jackson.databind.node.ObjectNode)source.path("draft")).put("histoire_clinique","Le médecin a écrit : contexte fictif à conserver ; aucune dyspnée.");
  try(var pdf=Loader.loadPDF(service().render(mapper.treeToValue(source,JobResponse.class)))){assertThat(text(pdf)).contains("Le médecin a écrit : contexte fictif à conserver ; aucune dyspnée.");}
 }

 @Test void nonBreakingHyphensAndDecomposedAccentsRenderWithoutChangingStoredText()throws Exception{
  var json=mapper.valueToTree(job(false));String original="Vérification des contre\u2011indications ; risque cardio\u2011vasculaire. Tempe\u0301rature 38,1 °C.";
  ((com.fasterxml.jackson.databind.node.ObjectNode)json.path("draft")).put("traitement_conduite",original);var source=mapper.treeToValue(json,JobResponse.class);
  try(var pdf=Loader.loadPDF(service().render(source))){assertThat(text(pdf)).contains("contre-indications","cardio-vasculaire","Température 38,1 °C");}
  assertThat(source.draft().plan()).isEqualTo(original);
 }
}