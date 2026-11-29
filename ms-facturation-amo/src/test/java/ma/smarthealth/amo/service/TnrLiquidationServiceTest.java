package ma.smarthealth.amo.service;

import ma.smarthealth.amo.service.LiquidationService.ActeItem;
import ma.smarthealth.amo.service.LiquidationService.LiquidationRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TnrLiquidationServiceTest {

    @Autowired
    private LiquidationService service;

    @Autowired
    private MockMvc mvc;

    @Test
    void liquideLaFseNominaleDuContratJson() throws Exception {
        mvc.perform(post("/api/v1/fse/liquidate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fse_id": "FSE-2026-00981",
                                  "ins": "INS-MA-2026-88492014",
                                  "organisme_amo": "CNSS",
                                  "inpe_praticien": "INPE-0451298",
                                  "type_parcours": "AMBULATOIRE",
                                  "date_soin": "2026-11-19",
                                  "actes": [{
                                    "code_ngap": "CS-150",
                                    "libelle": "Consultation médecin spécialiste",
                                    "montant_facture": 250.0,
                                    "tnr": 150.0
                                  }]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "fse_id": "FSE-2026-00981",
                          "montant_total_facture": 250.0,
                          "base_tnr": 150.0,
                          "taux_amo_applique": 0.7,
                          "part_amo_remboursee": 105.00,
                          "reste_a_charge": 145.00,
                          "statut_liquidation": "EN_COURS_ANALYSE_IA"
                        }
                        """, JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @CsvSource({"HOSPITALISATION, 0.90, 135.00, 115.00", "ALD, 1.00, 150.00, 100.00"})
    void appliqueLeTauxDuParcours(
            String parcours, String taux, String remboursement, String resteACharge
    ) {
        var reponse = service.liquidate(fse(parcours,
                new ActeItem("CS-150", "Consultation", new BigDecimal("250.00"), null)));

        assertThat(reponse.tauxAmoApplique()).isEqualByComparingTo(taux);
        assertThat(reponse.partAmoRemboursee()).isEqualTo(new BigDecimal(remboursement));
        assertThat(reponse.resteACharge()).isEqualTo(new BigDecimal(resteACharge));
    }

    @Test
    void cumuleLesActesEtPlafonneLaBaseDeRemboursementAuTotalFacture() {
        var reponse = service.liquidate(fse("AMBULATOIRE",
                new ActeItem("CG-100", "Consultation", new BigDecimal("80.00"), new BigDecimal("900.00")),
                new ActeItem("ACTE-HORS-CATALOGUE", "Acte complémentaire",
                        new BigDecimal("40.55"), new BigDecimal("30.00"))));

        assertThat(reponse.montantTotalFacture()).isEqualByComparingTo("120.55");
        assertThat(reponse.baseTnr()).isEqualByComparingTo("130.00");
        assertThat(reponse.partAmoRemboursee()).isEqualTo(new BigDecimal("84.39"));
        assertThat(reponse.resteACharge()).isEqualTo(new BigDecimal("36.16"));
    }

    @Test
    void exposeLaSanteDuService() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"status":"UP","service":"ms-facturation-amo","port":8002}
                        """, JsonCompareMode.STRICT));
    }

    private static LiquidationRequest fse(String parcours, ActeItem... actes) {
        return new LiquidationRequest("FSE-2026-00981", "INS-MA-2026-88492014", "CNSS",
                "INPE-0451298", parcours, LocalDate.of(2026, 11, 19), List.of(actes));
    }
}
