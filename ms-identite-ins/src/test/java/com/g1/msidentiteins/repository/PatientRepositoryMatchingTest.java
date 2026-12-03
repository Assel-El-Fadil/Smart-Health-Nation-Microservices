package com.g1.msidentiteins.repository;

import com.g1.msidentiteins.entity.IdentityStatus;
import com.g1.msidentiteins.entity.Patient;
import com.g1.msidentiteins.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LOT 2 repository prefilter and locking on the real MySQL/Flyway schema (V1-V4).
 * The database is provided by {@link TestDatabase}; the whole test is skipped when neither
 * Docker nor an external IT_DB_* database is available. Every test inserts its own rows.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnabledIf(value = "com.g1.msidentiteins.support.TestDatabase#available", disabledReason = TestDatabase.DISABLED_REASON)
class PatientRepositoryMatchingTest {

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
    }

    @BeforeEach
    void insertTestPatients() {
        // Two patients share a CNIE (duplicate case); findByCnie is used only on unique CNIEs.
        // RT9... CNIEs never collide with identities committed to the shared test database by other
        // test classes (e.g. the LOT 3 dev seeder's AB123456 / CD789012). This class's own rows are
        // rolled back after each test (@DataJpaTest).
        save("INS-MATCH-1", "RT900001", "ALAMI", "M", LocalDate.of(1990, 1, 15), IdentityStatus.QUALIFIEE);
        save("INS-MATCH-2", "RT900001", "ALAMI", "F", LocalDate.of(1990, 2, 20), IdentityStatus.VALIDEE);
        save("INS-MATCH-3", "RT900003", "BENNANI", "F", LocalDate.of(1992, 5, 5), IdentityStatus.FUSIONNEE);
        save("INS-MATCH-4", "RT900004", "CHERIF", "M", LocalDate.of(1985, 3, 3), IdentityStatus.QUALIFIEE);
        save("INS-MATCH-5", "RT900005", "IDRISSI", "M", LocalDate.of(1990, 6, 6), IdentityStatus.FUSIONNEE);
    }

    @Test
    void v4IndexesExist() {
        assertThat(indexColumns("patient", "ix_patient_sexe_dob"))
                .containsExactly("sexe", "date_naissance");
        assertThat(indexColumns("local_identifier", "ix_local_identifier_patient"))
                .containsExactly("patient_id");
    }

    @Test
    void exactCnieLookupIsAvailable() {
        assertThat(patientRepository.findByCnie("RT900004"))
                .isPresent()
                .get()
                .extracting(Patient::getIns)
                .isEqualTo("INS-MATCH-4");
        assertThat(patientRepository.findByCnie("UNKNOWN-CNIE")).isEmpty();
    }

    @Test
    void duplicateCnieReturnsTwoRows() {
        assertThat(patientRepository.findAllByCnie("RT900001"))
                .extracting(Patient::getIns)
                .containsExactlyInAnyOrder("INS-MATCH-1", "INS-MATCH-2");
        assertThat(patientRepository.findAllByCnieIgnoreCase("rt900001"))
                .extracting(Patient::getIns)
                .containsExactlyInAnyOrder("INS-MATCH-1", "INS-MATCH-2");
    }

    @Test
    void findCandidatesFiltersBySexeDateAndStatus() {
        LocalDate from = LocalDate.of(1990, 1, 1);
        LocalDate to = LocalDate.of(1990, 12, 31);

        assertThat(patientRepository.findCandidates(
                "M", from, to, IdentityStatus.FUSIONNEE, PageRequest.of(0, 200)))
                .extracting(Patient::getIns)
                .containsExactly("INS-MATCH-1");

        assertThat(patientRepository.findCandidates(
                null, from, to, IdentityStatus.FUSIONNEE, PageRequest.of(0, 200)))
                .extracting(Patient::getIns)
                .containsExactlyInAnyOrder("INS-MATCH-1", "INS-MATCH-2");
    }

    @Test
    void findByIdForUpdateReturnsPatient() {
        Long id = patientRepository.findByIns("INS-MATCH-1").orElseThrow().getId();

        assertThat(patientRepository.findByIdForUpdate(id))
                .isPresent()
                .get()
                .extracting(Patient::getIns)
                .isEqualTo("INS-MATCH-1");
    }

    private void save(String ins, String cnie, String nom, String sexe, LocalDate dateNaissance,
                      IdentityStatus statut) {
        Patient patient = new Patient();
        patient.setIns(ins);
        patient.setCnie(cnie);
        patient.setNom(nom);
        patient.setPrenom("AMINE");
        patient.setSexe(sexe);
        patient.setDateNaissance(dateNaissance);
        patient.setStatut(statut);
        patientRepository.save(patient);
    }

    private List<String> indexColumns(String table, String index) {
        return jdbcTemplate.queryForList(
                "select COLUMN_NAME from information_schema.STATISTICS "
                        + "where TABLE_SCHEMA = database() and TABLE_NAME = ? and INDEX_NAME = ? "
                        + "order by SEQ_IN_INDEX",
                String.class, table, index);
    }
}
