package com.g5.scribe;
import com.g5.scribe.service.*;
import com.g5.scribe.config.AiProperties;
import com.g5.scribe.domain.ScribeJob;
import com.g5.scribe.dto.ConsultationContext;
import com.g5.scribe.exception.ScribeException;
import org.springframework.mock.env.MockEnvironment;
import org.junit.jupiter.api.*;
import java.time.Instant;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
class ExternalAiDataPolicyTest {
 AiProperties ai;ConsultationAccess access;MockEnvironment env;ScribeJob job;ExternalAiDataPolicy policy;
 @BeforeEach void setup(){ai=new AiProperties();ai.setMode("real");access=mock(ConsultationAccess.class);env=new MockEnvironment();env.setActiveProfiles("local");job=new ScribeJob();job.patientIns="INS-FICTIF";job.encounterId="CONSULT-FICTIVE";policy=new ExternalAiDataPolicy(ai,access,env);when(access.require(anyString(),anyString())).thenReturn(context(true));}
 ConsultationContext context(boolean fictitious){return new ConsultationContext("INS-FICTIF","CONSULT-FICTIVE","Patient fictif","2026-12-05T09:00:00Z","INPE-DEMO","Etablissement fictif","Toux fictive","Non précisé",fictitious,"Consultation externe");}
 @Test void requiresExplicitConfirmation(){assertThatThrownBy(()->policy.requireAllowed(job)).isInstanceOfSatisfying(ScribeException.class,e->assertThat(e.status.value()).isEqualTo(428));}
 @Test void allowsConfirmedFictitiousLocalData(){job.fictitiousDataConfirmedAt=Instant.now();assertThatCode(()->policy.requireAllowed(job)).doesNotThrowAnyException();}
 @Test void refusesRealPatientEvenWithConfirmation(){job.fictitiousDataConfirmedAt=Instant.now();when(access.require(anyString(),anyString())).thenReturn(context(false));assertThatThrownBy(()->policy.requireAllowed(job)).isInstanceOfSatisfying(ScribeException.class,e->assertThat(e.status.value()).isEqualTo(403));}
 @Test void productionDoesNotEnableExternalClinicalProcessing(){job.fictitiousDataConfirmedAt=Instant.now();env.setActiveProfiles("production");assertThatThrownBy(()->policy.requireAllowed(job)).isInstanceOf(ScribeException.class);}
}