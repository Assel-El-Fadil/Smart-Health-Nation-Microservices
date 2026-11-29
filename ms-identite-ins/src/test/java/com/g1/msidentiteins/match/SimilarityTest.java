package com.g1.msidentiteins.match;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SimilarityTest {

    @Test
    void levenshteinComputesKnownDistances() {
        assertThat(Similarity.levenshtein("kitten", "sitting")).isEqualTo(3);
        assertThat(Similarity.levenshtein("ALAMI", "ALAMI")).isEqualTo(0);
        assertThat(Similarity.levenshtein("ALAMI", "ALAMO")).isEqualTo(1);
        assertThat(Similarity.levenshtein(null, "ABC")).isEqualTo(3);
        assertThat(Similarity.levenshtein("ABC", null)).isEqualTo(3);
        assertThat(Similarity.levenshtein(null, null)).isEqualTo(0);
    }

    @Test
    void ratioHandlesBoundaries() {
        assertThat(Similarity.ratio("", "")).isEqualTo(1.0d);
        assertThat(Similarity.ratio(null, null)).isEqualTo(1.0d);
        assertThat(Similarity.ratio("ABC", "")).isEqualTo(0.0d);
        assertThat(Similarity.ratio("", "ABC")).isEqualTo(0.0d);
        assertThat(Similarity.ratio("ABC", "ABC")).isCloseTo(1.0d, within(0.000001d));
        assertThat(Similarity.ratio("ABCD", "ABCE")).isCloseTo(0.75d, within(0.000001d));
    }

    @Test
    void nameReturnsExpectedScores() {
        assertThat(Similarity.name("ALAMI", "ALAMI")).isEqualTo(1.0d);
        assertThat(Similarity.name("ALAMI", "AL AMI")).isEqualTo(0.85d);
        assertThat(Similarity.name("BENALI", "BIN ALI")).isEqualTo(0.85d);
        // IDRISSY normalizes to IDRISSI via the whole-token transliteration map, so the names are normalized-equal.
        assertThat(Similarity.name("IDRISSI", "IDRISSY")).isEqualTo(1.0d);
        assertThat(NameNormalizer.phoneticKey("IDRISSI")).isEqualTo(NameNormalizer.phoneticKey("IDRISSY"));

        // Above threshold: 4-char difference out of 8 => ratio 0.5 is too low; use close name.
        assertThat(Similarity.name("MOUNIR", "MOUNIRR")).isCloseTo(6d / 7d, within(0.000001d));
        assertThat(Similarity.name("MOUNIR", "MOUNIRR")).isGreaterThanOrEqualTo(0.60d);

        assertThat(Similarity.name("ALAMI", "ZZZZZZ")).isEqualTo(0.0d);
    }

    @Test
    void nameUsesNormalizedEquality() {
        assertThat(Similarity.name("  Élodie ", "ELODIE")).isEqualTo(1.0d);
    }
}
