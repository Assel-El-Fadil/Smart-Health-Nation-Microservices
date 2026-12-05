package com.g1.msidentiteins.match;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pure-Java normalization for identity name comparison.
 *
 * <p>Normalization is used only for comparison; display spelling is never altered.</p>
 */
public final class NameNormalizer {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern PUNCTUATION_OR_SEPARATOR = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern TRAILING_SILENT_S = Pattern.compile("(?<!S)S$");

    /**
     * Whole-token transliteration/canonicalization map. Replacements are applied on normalized tokens only,
     * never as substrings inside a larger token, so {@code ALAMI} remains {@code ALAMI} while the separate
     * tokens {@code AL} and {@code AMI} are preserved.
     */
    private static final Map<String, String> TOKEN_CANONICAL = Map.of(
            "EL", "AL",
            "AL", "AL",
            "BIN", "BEN",
            "BEN", "BEN",
            "BN", "BEN",
            "IDRISSY", "IDRISSI",
            "HADAD", "HADDAD",
            "AISSA", "AYSSA",
            "OU", "EE"
    );

    private NameNormalizer() {
    }

    /**
     * Normalizes a raw name for comparison.
     *
     * <p>Rules: null-safe to {@code ""}; trim; uppercase with {@link Locale#ROOT}; NFKD decomposition;
     * strip diacritics; replace punctuation/separators by spaces; collapse whitespace to a single space;
     * apply explicit whole-token transliteration pairs
     * ({@code EL|AL|AL- -> AL}, {@code BIN|BEN|BN -> BEN}, {@code IDRISSY -> IDRISSI},
     * {@code HADAD -> HADDAD}, {@code AISSA -> AYSSA}, {@code OU -> EE}).</p>
     *
     * @param raw raw input, possibly null
     * @return normalized comparison value, never null
     */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String value = raw.trim().toUpperCase(Locale.ROOT);
        value = Normalizer.normalize(value, Normalizer.Form.NFKD);
        value = DIACRITICS.matcher(value).replaceAll("");
        value = PUNCTUATION_OR_SEPARATOR.matcher(value).replaceAll(" ");
        value = WHITESPACE.matcher(value).replaceAll(" ").trim();
        if (value.isEmpty()) {
            return "";
        }
        String[] tokens = WHITESPACE.split(value);
        for (int i = 0; i < tokens.length; i++) {
            tokens[i] = TOKEN_CANONICAL.getOrDefault(tokens[i], tokens[i]);
        }
        return String.join(" ", tokens);
    }

    /**
     * Builds a phonetic comparison key from a raw name.
     *
     * <p>The key starts from {@link #normalize(String)}, removes spaces, then applies a simple
     * French/Arabic phonetic folding: {@code PH -> F} and removal of a final silent {@code S}
     * (when not doubled). The transliteration map from {@link #normalize(String)} is therefore included.</p>
     *
     * @param raw raw input, possibly null
     * @return phonetic key, never null
     */
    public static String phoneticKey(String raw) {
        String normalized = normalize(raw);
        if (normalized.isEmpty()) {
            return "";
        }
        String key = normalized.replace(" ", "");
        key = phoneticFold(key);
        return key;
    }

    private static String phoneticFold(String value) {
        String folded = value;
        if (folded.contains("PH")) {
            folded = folded.replace("PH", "F");
        }
        // Simple French/Arabic-friendly folding: keep CH as CH; remove a final silent S.
        if (folded.length() > 1) {
            folded = TRAILING_SILENT_S.matcher(folded).replaceFirst("");
        }
        return folded;
    }
}
