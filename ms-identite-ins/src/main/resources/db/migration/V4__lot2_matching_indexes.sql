-- LOT 2: candidate prefilter for POST /api/v1/ins/match (MySQL 8.4, same dialect as V1-V3).
CREATE INDEX ix_patient_sexe_dob ON patient (sexe, date_naissance);
CREATE INDEX ix_local_identifier_patient ON local_identifier (patient_id);
