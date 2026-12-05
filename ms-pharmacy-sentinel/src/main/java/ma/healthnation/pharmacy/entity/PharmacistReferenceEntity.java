package ma.healthnation.pharmacy.entity;

/** Reference to a pharmacist managed by IAM; credentials and role assignments remain external. */
public record PharmacistReferenceEntity(String userId, String inpe, String pharmacyCode) {
}
