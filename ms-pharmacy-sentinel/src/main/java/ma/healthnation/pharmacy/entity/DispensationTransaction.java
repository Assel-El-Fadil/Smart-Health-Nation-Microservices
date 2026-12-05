package ma.healthnation.pharmacy.entity;

import java.time.Instant;

public record DispensationTransaction(String hash, Instant confirmedAt, String dpi, int expectedLines) {}
