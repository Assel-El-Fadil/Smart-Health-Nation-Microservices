package com.g5.scribe.service;
import com.g5.scribe.dto.*;
import com.g5.scribe.config.PdfProperties;
import com.g5.scribe.exception.ScribeException;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.core.io.ResourceLoader;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
@Service
public class PdfReportService {
 private static final String MISSING="Non renseigné";
 private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm",Locale.FRANCE).withZone(ZoneId.of("Europe/Paris"));
 private final ReportPresentationService presentation;private final PdfProperties properties;private final ResourceLoader resources;
 public PdfReportService(ReportPresentationService presentation,PdfProperties properties,ResourceLoader resources){this.presentation=presentation;this.properties=properties;this.resources=resources;}
 public byte[] render(JobResponse job){
  if(job.expired())throw new ScribeException(HttpStatus.GONE,"Ce brouillon temporaire n'est plus disponible.");
  if(job.draft()==null)throw new ScribeException(HttpStatus.CONFLICT,"Enregistrez un compte rendu avant de l'exporter.");
  boolean validated=job.validatedAt()!=null&&job.validatedBy()!=null&&!job.validatedBy().isBlank();
  try(var doc=new PDDocument();var out=new ByteArrayOutputStream();var fontStream=PdfReportService.class.getResourceAsStream("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")){
   if(fontStream==null)throw new IOException("Police PDF indisponible");
   var font=PDType0Font.load(doc,fontStream);var layout=new Layout(doc,font,validated,logo(doc),job,properties);layout.page();
   var context=job.consultation();String title=job.reportTemplate()==ReportTemplate.SOAP?"NOTE CLINIQUE SOAP":"COMPTE RENDU DE CONSULTATION";
   layout.documentTitle(title);layout.patientCard();
   if(job.reportTemplate()==ReportTemplate.SOAP){for(var section:presentation.sections(job.draft(),ReportTemplate.SOAP))layout.section(section.title(),section.content());}
   else{
    var r=job.draft();
    layout.section("1. Motif de consultation",r.motif());layout.section("2. Histoire de la maladie",r.histoire());
    layout.section("3. Antécédents et allergies",r.antecedents());layout.section("4. Examen clinique",r.observations());
    layout.section("5. Examens complémentaires",r.examens());layout.section("6. Évaluation et diagnostic",r.evaluation());
    layout.section("7. Prise en charge et conduite à tenir",r.plan());layout.section("8. Recommandations et suivi",r.suivi());layout.section("9. Conclusion clinique",r.conclusion());
   }
   if(validated){layout.ensure(70);layout.gap(10);layout.rule();layout.paragraph("VALIDATION MÉDICALE",10,17,true);layout.paragraph("Médecin validateur : "+display(properties.professionalName(job.validatedBy())),10,16,false);layout.paragraph("Date de validation : "+formatDate(job.validatedAt()),10,16,false);}
   layout.finish();var info=new PDDocumentInformation();info.setTitle(title);info.setCreator("Maroc Smart Health Nation");info.setSubject("Compte rendu médical");doc.setDocumentInformation(info);doc.save(out);return out.toByteArray();
  }catch(IllegalArgumentException e){throw new ScribeException(HttpStatus.UNPROCESSABLE_ENTITY,"Un caractère du document ne peut pas être exporté avec la police PDF disponible.");}
  catch(IOException e){throw new ScribeException(HttpStatus.INTERNAL_SERVER_ERROR,"Le PDF n'a pas pu être préparé. Vérifiez notamment le logo configuré. Votre document est conservé.");}
 }
 private PDImageXObject logo(PDDocument doc)throws IOException{
  if(!available(properties.getLogoPath()))return null;
  var resource=resources.getResource(properties.getLogoPath());
  if(PdfProperties.DEFAULT_LOGO.equals(properties.getLogoPath())&&!resource.exists())return null;
  try(var input=resource.getInputStream()){byte[] bytes=input.readNBytes(5*1024*1024+1);if(bytes.length>5*1024*1024)throw new IOException("Logo trop volumineux");return PDImageXObject.createFromByteArray(doc,bytes,"institution-logo");}
 }
 private static String pdfText(String value){return java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFC).replace('\u2011','-').replace("\u200B","").replace("\u2060","").replace("\uFEFF","");}
 private static boolean available(String value){return value!=null&&!value.isBlank();}
 /** Display-only labels: never applied to the clinician's saved clinical paragraphs. */
 private static String display(String value){
  if(!available(value))return MISSING;
  String label=value.replaceAll("(?iu)\\s*\\((?:fictif|fictive|fictifs|fictives)\\)","").strip();
  if(label.matches("(?isu).*(?:ficti[fv]|démonstration|demonstration|INPE-DEMO|[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}).*"))return MISSING;
  return label.isBlank()?MISSING:label;
 }
 private String consultationDate(ConsultationContext context){try{return DATE.format(OffsetDateTime.parse(context.consultationDate()).toInstant());}catch(Exception e){return MISSING;}}
 private static String formatDate(Instant value){return value==null?MISSING:DATE.format(value);}
 private static class Layout {
  final PDDocument doc;final PDFont font;final boolean validated;final PDImageXObject logo;final JobResponse job;final PdfProperties properties;PDPageContentStream stream;float y;final float left=48,width=499;
  Layout(PDDocument doc,PDFont font,boolean validated,PDImageXObject logo,JobResponse job,PdfProperties properties){this.doc=doc;this.font=font;this.validated=validated;this.logo=logo;this.job=job;this.properties=properties;}

  void page()throws IOException{
   if(stream!=null)stream.close();var page=new PDPage(PDRectangle.A4);doc.addPage(page);stream=new PDPageContentStream(doc,page);
   if(logo!=null){float scale=Math.min(108f/logo.getWidth(),90f/logo.getHeight());float h=logo.getHeight()*scale,w=logo.getWidth()*scale;stream.drawImage(logo,left+(108-w)/2,738+(90-h)/2,w,h);}
   stream.setStrokingColor(.05f,.53f,.56f);stream.setLineWidth(.8f);stream.moveTo(186,734);stream.lineTo(186,820);stream.stroke();
   text("Maroc Smart Health Nation",202,806,14,true);
   var context=job.consultation();
   String facility=available(properties.getEstablishment())?properties.getEstablishment():context!=null&&!context.fictitious()?context.establishment():null;
   String medicalService=available(properties.getMedicalService())?properties.getMedicalService():context!=null&&!context.fictitious()?context.medicalService():null;
   headerLine("Établissement : "+display(facility),202,787,8.5f,335);
   headerLine("Service : "+display(medicalService),202,772,8.5f,335);
   headerLine("Consultation : "+display(job.encounterId()),202,754,8,335);
   text("Date : "+formatDate(validated?job.validatedAt():job.updatedAt()),202,741,8,false);
   stream.setStrokingColor(.05f,.53f,.56f);stream.setLineWidth(.9f);stream.moveTo(left,722);stream.lineTo(left+width,722);stream.stroke();y=699;
  }
  void headerLine(String value,float x,float baseline,float size,float maxWidth)throws IOException{
   // Keep unusually long institutional names inside the header, without truncation.
   float fitted=size;while(fitted>6&&measure(value)/1000*fitted>maxWidth)fitted-=.25f;
   if(measure(value)/1000*fitted>maxWidth)throw new IOException("En-tête institutionnel trop long");text(value,x,baseline,fitted,false);
  }
  void documentTitle(String title)throws IOException{center(title,y,17,true);y-=22;}
  void patientCard()throws IOException{
   var context=job.consultation();float top=y,bottom=y-78;
   stream.setNonStrokingColor(.96f,.98f,.98f);stream.setStrokingColor(.83f,.89f,.90f);stream.setLineWidth(.8f);rounded(left,bottom,width,78,8);stream.fillAndStroke();
   stream.setStrokingColor(.04f,.57f,.58f);stream.setLineWidth(2);stream.moveTo(left+11,bottom+12);stream.lineTo(left+11,top-12);stream.stroke();
   headerLine("Patient : "+display(context==null?null:context.patientName()),left+24,top-19,9,245);
   headerLine("INS : "+display(job.patientIns()),left+278,top-19,9,211);
   text("Âge : Non renseigné",left+24,top-39,9,false);
   headerLine("Médecin : "+display(properties.professionalName(job.doctorInpe())),left+278,top-39,9,211);
   String consultationDate=MISSING;try{consultationDate=DATE.format(OffsetDateTime.parse(context.consultationDate()).toInstant());}catch(Exception ignored){}
   headerLine("Consultation du : "+consultationDate,left+24,top-59,8.5f,450);y=bottom-18;
  }
  void rounded(float x,float baseline,float w,float h,float radius)throws IOException{
   float c=radius*.55228475f;stream.moveTo(x+radius,baseline);stream.lineTo(x+w-radius,baseline);stream.curveTo(x+w-radius+c,baseline,x+w,baseline+radius-c,x+w,baseline+radius);stream.lineTo(x+w,baseline+h-radius);stream.curveTo(x+w,baseline+h-radius+c,x+w-radius+c,baseline+h,x+w-radius,baseline+h);stream.lineTo(x+radius,baseline+h);stream.curveTo(x+radius-c,baseline+h,x,baseline+h-radius+c,x,baseline+h-radius);stream.lineTo(x,baseline+radius);stream.curveTo(x,baseline+radius-c,x+radius-c,baseline,x+radius,baseline);stream.closePath();
  }
  void center(String value,float baseline,float size,boolean heading)throws IOException{text(value,left+(width-measure(value)/1000*size)/2,baseline,size,heading);}
  void gap(float h)throws IOException{ensure(h);y-=h;}
  void ensure(float height)throws IOException{if(y-height<96)page();}
  void rule()throws IOException{ensure(20);y-=7;stream.setStrokingColor(.78f,.84f,.86f);stream.setLineWidth(.5f);stream.moveTo(left,y);stream.lineTo(left+width,y);stream.stroke();y-=13;}
  void section(String title,String body)throws IOException{
   ensure(46);gap(8);String number="",label=title;if(title.matches("^[1-9]\\. .*")){number=title.substring(0,1);label=title.substring(3);}
   stream.setNonStrokingColor(.91f,.96f,.95f);rounded(left+25,y-4,width-25,18,3);stream.fill();
   if(!number.isEmpty()){stream.setNonStrokingColor(.02f,.43f,.41f);rounded(left,y-4,18,18,4);stream.fill();stream.beginText();stream.setFont(font,10);stream.setNonStrokingColor(1f,1f,1f);stream.newLineAtOffset(left+6,y+1);stream.showText(number);stream.endText();}
   text(label,left+32,y+1,10,true);y-=21;
   for(String line:lines(available(body)?body:MISSING,10,width-32)){ensure(14);text(line,left+32,y,10,false);y-=14;}
  }
  List<String> lines(String value,float size,float maxWidth)throws IOException{
   var result=new ArrayList<String>();String clean=pdfText(value==null?MISSING:value).replaceAll("[\\p{Cntrl}&&[^\\n\\t]]","").replace('\t',' ');
   for(String line:clean.split("\\R",-1)){String current="";for(String word:line.split(" +")){
    if(measure(current+(current.isEmpty()?"":" ")+word)/1000*size<=maxWidth){current+=(current.isEmpty()?"":" ")+word;continue;}
    if(!current.isEmpty()){result.add(current);current="";}
    for(int offset=0;offset<word.length();){int cp=word.codePointAt(offset);String next=new String(Character.toChars(cp));offset+=Character.charCount(cp);if(!current.isEmpty()&&measure(current+next)/1000*size>maxWidth){result.add(current);current="";}current+=next;}
   }result.add(current);}return result;
  }
  void metaRow(String label1,String value1,String label2,String value2)throws IOException{var a=lines(value1,10,230);var b=lines(value2,10,230);float height=16+Math.max(a.size(),b.size())*14;ensure(height+6);text(label1,left,y,8.5f,true);text(label2,left+260,y,8.5f,true);float top=y-14;for(int i=0;i<a.size();i++)text(a.get(i),left,top-i*14,10,false);for(int i=0;i<b.size();i++)text(b.get(i),left+260,top-i*14,10,false);y-=height+6;}
  void paragraph(String value,float size,float leading,boolean heading)throws IOException{for(String line:lines(value,size,width)){ensure(leading);text(line,left,y,size,heading);y-=leading;}}
  float measure(String value)throws IOException{return font.getStringWidth(pdfText(value));}
  void text(String s,float x,float y,float size,boolean heading)throws IOException{s=pdfText(s);stream.beginText();stream.setFont(font,size);if(heading)stream.setNonStrokingColor(22/255f,46/255f,65/255f);else stream.setNonStrokingColor(49/255f,63/255f,72/255f);stream.newLineAtOffset(x,y);if(heading){stream.setStrokingColor(22/255f,46/255f,65/255f);stream.setLineWidth(.16f);stream.setRenderingMode(org.apache.pdfbox.pdmodel.graphics.state.RenderingMode.FILL_STROKE);}stream.showText(s);stream.setRenderingMode(org.apache.pdfbox.pdmodel.graphics.state.RenderingMode.FILL);stream.endText();}
  void finish()throws IOException{stream.close();int total=doc.getNumberOfPages();for(int i=0;i<total;i++){stream=new PDPageContentStream(doc,doc.getPage(i),PDPageContentStream.AppendMode.APPEND,true);stream.setStrokingColor(.82f,.88f,.89f);stream.setLineWidth(.5f);stream.moveTo(left,79);stream.lineTo(left+width,79);stream.stroke();String status=validated?"COMPTE RENDU VALIDÉ":"BROUILLON — NON VALIDÉ";stream.beginText();stream.setFont(font,12);if(validated)stream.setNonStrokingColor(.02f,.43f,.41f);else stream.setNonStrokingColor(.78f,.08f,.13f);stream.newLineAtOffset(left+(width-measure(status)/1000*12)/2,59);stream.showText(status);stream.endText();center("Maroc Smart Health Nation • Compte rendu de consultation",42,7.5f,false);text("Page "+(i+1)+" / "+total,480,27,8,false);stream.close();}}
 }
}
