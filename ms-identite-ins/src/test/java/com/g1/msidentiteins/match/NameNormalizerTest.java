package com.g1.msidentiteins.match;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NameNormalizerTest {

    @Test
    void normalizeHandlesNullAndBlank() {
        assertThat(NameNormalizer.normalize(null)).isEmpty();
        assertThat(NameNormalizer.normalize("")).isEmpty();
        assertThat(NameNormalizer.normalize("   \t  ")).isEmpty();
    }

    @Test
    void normalizeRemovesDiacriticsPunctuationAndCollapsesWhitespace() {
        assertThat(NameNormalizer.normalize("  Élodie  \n  Dupont-Martin ")).isEqualTo("ELODIE DUPONT MARTIN");
        assertThat(NameNormalizer.normalize("A.,;:!?'\"()[]{}")).isEqualTo("A");
    }

    @Test
    void normalizeAppliesWholeTokenTransliterations() {
        assertThat(NameNormalizer.normalize("AL AMI")).isEqualTo("AL AMI");
        assertThat(NameNormalizer.normalize("ALAMI")).isEqualTo("ALAMI");
        assertThat(NameNormalizer.normalize("BIN ALI")).isEqualTo("BEN ALI");
        assertThat(NameNormalizer.normalize("BENALI")).isEqualTo("BENALI");
        assertThat(NameNormalizer.normalize("IDRISSY")).isEqualTo("IDRISSI");
        assertThat(NameNormalizer.normalize("HADAD")).isEqualTo("HADDAD");
        assertThat(NameNormalizer.normalize("AISSA")).isEqualTo("AYSSA");
    }

    @Test
    void phoneticKeyIsSharedForRequiredVariants() {
        assertThat(NameNormalizer.phoneticKey("ALAMI"))
                .isEqualTo(NameNormalizer.phoneticKey("AL AMI"))
                .isEqualTo("ALAMI");
        assertThat(NameNormalizer.phoneticKey("BENALI"))
                .isEqualTo(NameNormalizer.phoneticKey("BIN ALI"))
                .isEqualTo("BENALI");
        assertThat(NameNormalizer.phoneticKey("IDRISSI"))
                .isEqualTo(NameNormalizer.phoneticKey("IDRISSY"))
                .isEqualTo("IDRISSI");
    }

    @Test
    void phoneticKeyHandlesNullAndBlank() {
        assertThat(NameNormalizer.phoneticKey(null)).isEmpty();
        assertThat(NameNormalizer.phoneticKey(" ")).isEmpty();
    }
}
