package ma.smarthealth.g5.discharge.client;

import java.util.List;
import ma.smarthealth.g5.discharge.dto.EncounterSummaryDto;
import ma.smarthealth.g5.discharge.security.G1Identity;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Internal local catalogue; this is not an external G4 contract. */
@RestController
@Profile("local & !mysql & !prod & !production")
@RequestMapping("/api/local/catalog")
public class LocalEncounterCatalogController {
    private final LocalG4DpiClient dpi;
    public LocalEncounterCatalogController(LocalG4DpiClient dpi) { this.dpi = dpi; }

    @GetMapping("/patients/{ins}/encounters")
    public List<EncounterSummaryDto> encounters(@PathVariable String ins) {
        G1Identity identity = G1Identity.require("MEDECIN");
        return dpi.findEncountersByPatientIns(ins).stream()
                .filter(e -> identity.activeHospital().equals(e.hospitalId()))
                .filter(e -> identity.inpe().equals(e.doctorInpe()))
                .toList();
    }
}
