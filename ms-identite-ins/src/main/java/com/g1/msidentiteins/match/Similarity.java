package com.g1.msidentiteins.match;

import java.util.Objects;

/**
 * String similarity helpers for identity matching.
 */
public final class Similarity {

    private Similarity() {
    }

    /**
     * Computes a case-sensitive Levenshtein edit distance.
     *
     * @param a first value, possibly null
     * @param b second value, possibly null
     * @return edit distance, treating null as empty
     */
    public static int levenshtein(String a, String b) {
        String left = a == null ? "" : a;
        String right = b == null ? "" : b;
        if (left.equals(right)) {
            return 0;
        }
        if (left.isEmpty()) {
            return right.length();
        }
        if (right.isEmpty()) {
            return left.length();
        }

        int leftLength = left.length();
        int rightLength = right.length();
        int[] previous = new int[rightLength + 1];
        int[] current = new int[rightLength + 1];

        for (int j = 0; j <= rightLength; j++) {
            previous[j] = j;
        }

        for (int i = 1; i <= leftLength; i++) {
            current[0] = i;
            char leftChar = left.charAt(i - 1);
            for (int j = 1; j <= rightLength; j++) {
                int cost = leftChar == right.charAt(j - 1) ? 0 : 1;
                int deletion = previous[j] + 1;
                int insertion = current[j - 1] + 1;
                int substitution = previous[j - 1] + cost;
                current[j] = Math.min(Math.min(deletion, insertion), substitution);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[rightLength];
    }

    /**
     * Computes a normalized similarity ratio from Levenshtein distance.
     *
     * @param a first value, possibly null
     * @param b second value, possibly null
     * @return 1.0 when both are empty, 0.0 when exactly one is empty, otherwise {@code 1 - distance / max(length)}
     */
    public static double ratio(String a, String b) {
        String left = a == null ? "" : a;
        String right = b == null ? "" : b;
        if (left.isEmpty() && right.isEmpty()) {
            return 1.0;
        }
        if (left.isEmpty() || right.isEmpty()) {
            return 0.0;
        }
        int max = Math.max(left.length(), right.length());
        return 1.0d - ((double) levenshtein(left, right) / (double) max);
    }

    /**
     * Computes a name similarity score using normalization and phonetic folding.
     *
     * <p>Returns 1.0 when normalized names are equal, 0.85 when phonetic keys are equal,
     * otherwise the Levenshtein ratio of normalized names when it is at least 0.60, else 0.0.</p>
     *
     * @param a first raw name, possibly null
     * @param b second raw name, possibly null
     * @return similarity score between 0.0 and 1.0
     */
    public static double name(String a, String b) {
        String normalizedA = NameNormalizer.normalize(a);
        String normalizedB = NameNormalizer.normalize(b);
        if (Objects.equals(normalizedA, normalizedB)) {
            return 1.0d;
        }

        String phoneticA = NameNormalizer.phoneticKey(a);
        String phoneticB = NameNormalizer.phoneticKey(b);
        if (!phoneticA.isEmpty() && Objects.equals(phoneticA, phoneticB)) {
            return 0.85d;
        }

        double normalizedRatio = ratio(normalizedA, normalizedB);
        return normalizedRatio >= 0.60d ? normalizedRatio : 0.0d;
    }
}
