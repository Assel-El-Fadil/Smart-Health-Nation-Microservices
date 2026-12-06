package com.g5.scribe.service;
import com.g5.scribe.client.ClinicalStructuringClient;
import com.g5.scribe.dto.ClinicalReport;
import com.g5.scribe.domain.ScribeDraft;
import com.g5.scribe.repository.ScribeDraftRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import java.time.*;
@Service
public class ClinicalReportService {
 private final ClinicalStructuringClient client; private final ScribeDraftRepository drafts; private final ObjectMapper mapper; private final long ttl;
 public ClinicalReportService(ClinicalStructuringClient client,ScribeDraftRepository drafts,ObjectMapper mapper,@Value("${scribe.draft-ttl-hours:24}") long ttl) {
  this.client=client;this.drafts=drafts;this.mapper=mapper;this.ttl=ttl;
  if(ttl<1) throw new IllegalArgumentException("TTL positif obligatoire");
 }
 public ClinicalReport generate(String text) {return client.structure(text);}
 public ClinicalReport reformulate(String text,ClinicalReport report,String section,java.util.List<com.g5.scribe.dto.RewriteOption> options){return client.reformulate(text,report,section,options);}
 public ScribeDraft save(String jobId,ClinicalReport report) {
  var d=drafts.findByJobId(jobId).orElseGet(ScribeDraft::new);
  d.jobId=jobId;d.updatedAt=Instant.now();if(d.expiresAt==null) d.expiresAt=d.updatedAt.plus(Duration.ofHours(ttl));
  try {d.draftContent=mapper.writeValueAsString(report);} catch(Exception e){throw new IllegalStateException("Encodage du brouillon impossible");}
  return drafts.save(d);
 }
 public ClinicalReport decode(ScribeDraft d) {
  try{return mapper.readValue(d.draftContent,ClinicalReport.class);}catch(Exception e){throw new IllegalStateException("Brouillon illisible");}
 }
}