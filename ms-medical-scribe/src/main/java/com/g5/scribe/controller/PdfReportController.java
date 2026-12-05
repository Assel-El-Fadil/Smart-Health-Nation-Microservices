package com.g5.scribe.controller;
import com.g5.scribe.service.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
@RestController @RequestMapping("/api/v1/scribe/jobs")
public class PdfReportController {
 private final MedicalScribeService jobs;private final PdfReportService pdf;
 public PdfReportController(MedicalScribeService jobs,PdfReportService pdf){this.jobs=jobs;this.pdf=pdf;}
 @GetMapping(value="/{id}/pdf",produces=MediaType.APPLICATION_PDF_VALUE)
 public ResponseEntity<byte[]> export(@PathVariable String id,@RequestParam(defaultValue="false")boolean download){
  var job=jobs.get(id);var bytes=pdf.render(job);
  var disposition=(download?ContentDisposition.attachment():ContentDisposition.inline()).filename("compte-rendu-consultation.pdf").build();
  return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noStore()).header(HttpHeaders.CONTENT_DISPOSITION,disposition.toString()).body(bytes);
 }
}