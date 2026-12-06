package com.g4.msmdpclinique.repository;

import com.g4.msmdpclinique.entity.Consultation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface ConsultationRepository extends MongoRepository<Consultation, String> {

    List<Consultation> findByPatientId(String patientId);

    List<Consultation> findByDoctorInpe(String inpe);

    boolean existsByPatientIdAndDoctorInpeAndStatusNot(String patientId, String inpe, String status);

    /** The consultations holding an attached file: how a storage key is traced to its patient. */
    List<Consultation> findByAttachedDocumentsStorageKey(String storageKey);
}
