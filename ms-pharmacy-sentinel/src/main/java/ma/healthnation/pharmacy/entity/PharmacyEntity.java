package ma.healthnation.pharmacy.entity;

/** Candidate local pharmacy profile; territory identifiers must follow the national registry contract. */
public record PharmacyEntity(
        String code,
        String name,
        String address,
        String regionCode,
        String provinceCode,
        String communeCode,
        String phone,
        boolean active) {
}
