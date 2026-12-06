package com.g5.scribe.client;
import com.g5.scribe.dto.*;
public interface ClinicalStructuringClient {
 ClinicalReport structure(String transcription);
 default ClinicalReport reformulate(String text,ClinicalReport draft,String section){return reformulate(text,draft,section,RewriteStyle.IMPROVE);}
 default ClinicalReport reformulate(String text,ClinicalReport draft,String section,RewriteStyle style){return reformulate(text,draft,section,java.util.List.of(RewriteOption.from(style)));}
 ClinicalReport reformulate(String text,ClinicalReport draft,String section,java.util.List<RewriteOption> options);
}