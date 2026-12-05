package ma.healthnation.pharmacy.entity;

/** Candidate catalogue entry; system/code is the stable reference pair until the M1 contract is agreed. */
public record MedicationEntity(
        String system,
        String code,
        String internationalNonproprietaryName,
        String brandName,
        String strength,
        String pharmaceuticalForm,
        String atcCode,
        String dispensingUnit) {
}
