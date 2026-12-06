package com.g5.scribe.dto;
public record ConsultationContext(String patientIns,String encounterId,String patientName,String consultationDate,
 String doctorInpe,String establishment,String motif,String allergies,boolean fictitious,String medicalService) {}