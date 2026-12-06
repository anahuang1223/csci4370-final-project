package com.dbfinalproject.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic, explainable recall matching rules.
 *
 * A product matches a recall by the strongest rule that applies:
 *   1. Exact UPC: the product's UPC is listed on the recall.
 *   2. Model + brand: the product's model number appears in the recall
 *      title or description, and its brand appears in the recall title,
 *      recalled product names or manufacturer names.
 *   3. Name + brand (fallback): the brand appears as above, and every
 *      keyword of the product name appears in the recall title or
 *      recalled product names.
 *
 * A product never matches on its name alone or its brand alone, and an
 * identifier the user entered that conflicts with the identifiers a recall
 * lists rules that recall out of the name + brand fallback.
 *
 * This class has no database access so the rules can be unit tested directly.
 */
public class RecallMatcher {

    public static final String RULE_UPC = "UPC";
    public static final String RULE_MODEL_BRAND = "MODEL_BRAND";
    public static final String RULE_NAME_BRAND = "NAME_BRAND";

    // Shortest identifiers that are specific enough to compare
    private static final int MIN_UPC_DIGITS = 6;
    private static final int MIN_MODEL_LENGTH = 3;

    // Words ignored when comparing product name keywords
    private static final Set<String> STOPWORDS = Set.of(
        "a", "an", "the", "of", "for", "with", "and", "or", "in", "on",
        "by", "to", "from", "my", "our", "new"
    );

    // Candidate model-number tokens in recall text, e.g. AK396H-MBK or 70018
    private static final Pattern MODEL_TOKEN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9./_-]*");

    /**
     * Product attributes read by the matcher (from User_Products).
     */
    public record ProductInfo(int userProductId, String productName, String brand, String modelNumber, String upc) {
    }

    /**
     * Recall attributes read by the matcher (from Recalls and its child tables).
     */
    public record RecallCandidate(int recallId, String title, String description,
                                  List<String> productNames, List<String> manufacturerNames, List<String> upcs) {
    }

    /**
     * A potential match, the rule that produced it and a readable reason.
     */
    public record MatchResult(int recallId, String rule, String reason) {
    }

    /**
     * Evaluates one owned product against one recall.
     * Returns an empty result when the product should not be matched.
     */
    public Optional<MatchResult> evaluate(ProductInfo product, RecallCandidate recall) {

        String upc = normalizeUpc(product.upc());
        String model = normalizeModel(product.modelNumber());
        List<String> brandTokens = tokens(product.brand());

        // Rule 1: exact UPC
        Set<String> recallUpcs = new HashSet<>();
        for (String recallUpc : safe(recall.upcs())) {
            String normalized = normalizeUpc(recallUpc);
            if (!normalized.isEmpty()) {
                recallUpcs.add(normalized);
            }
        }

        if (!upc.isEmpty() && recallUpcs.contains(upc)) {
            return Optional.of(new MatchResult(recall.recallId(), RULE_UPC,
                "Exact UPC match: UPC " + upc + " is listed on this recall."));
        }

        // Finds where (if anywhere) the brand appears in the recall
        String brandLocation = findBrandLocation(brandTokens, recall);
        String brandLabel = product.brand() == null ? "" : product.brand().strip();

        // Rule 2: model number + brand
        String recallText = join(recall.title(), recall.description());
        boolean recallListsModels = tokens(recallText).stream().map(RecallMatcher::stem).anyMatch("model"::equals);

        if (!model.isEmpty() && brandLocation != null && modelTokens(recallText).contains(model)) {
            return Optional.of(new MatchResult(recall.recallId(), RULE_MODEL_BRAND,
                "Model number match: model " + product.modelNumber().strip()
                    + " appears in the recall notice, and brand \"" + brandLabel
                    + "\" appears in the " + brandLocation + "."));
        }

        // Conflicts: an identifier the user entered contradicts the ones this recall lists
        if (!upc.isEmpty() && !recallUpcs.isEmpty()) {
            return Optional.empty();
        }
        if (!model.isEmpty() && recallListsModels) {
            return Optional.empty();
        }

        // Rule 3: product name keywords + brand
        if (brandLocation == null) {
            return Optional.empty();
        }

        List<String> keywords = nameKeywords(product.productName(), brandTokens);
        if (keywords.isEmpty()) {
            return Optional.empty();
        }

        Set<String> recallWords = new HashSet<>();
        for (String token : tokens(recall.title())) {
            recallWords.add(stem(token));
        }
        for (String productName : safe(recall.productNames())) {
            for (String token : tokens(productName)) {
                recallWords.add(stem(token));
            }
        }

        if (!recallWords.containsAll(keywords)) {
            return Optional.empty();
        }

        return Optional.of(new MatchResult(recall.recallId(), RULE_NAME_BRAND,
            "Name and brand match: brand \"" + brandLabel + "\" and the keywords "
                + String.join(", ", keywords)
                + " appear in this recall. No UPC or model number confirmed this match."));
    }

    // ------------------------------------------------------------------
    // Normalization (applied the same way to products and recalls)
    // ------------------------------------------------------------------

    /**
     * Keeps only the digits of a UPC, preserving leading zeros.
     * Returns an empty string when too few digits remain to be meaningful.
     */
    public static String normalizeUpc(String value) {
        if (value == null) {
            return "";
        }
        String digits = value.replaceAll("[^0-9]", "");
        return digits.length() >= MIN_UPC_DIGITS ? digits : "";
    }

    /**
     * Uppercases a model number and removes spaces and punctuation, so that
     * "ak396h mbk" and "AK396H-MBK" compare equal. Returns an empty string
     * when the result is too short or contains no digit.
     */
    public static String normalizeModel(String value) {
        if (value == null) {
            return "";
        }
        String compact = value.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (compact.length() < MIN_MODEL_LENGTH || !compact.matches(".*[0-9].*")) {
            return "";
        }
        return compact;
    }

    /**
     * Lowercases text, drops apostrophes, splits on anything that is not a
     * letter or digit, and removes the word "and" (so "&" and "and" are equivalent).
     */
    public static List<String> tokens(String value) {
        List<String> result = new ArrayList<>();
        if (value == null || value.isBlank()) {
            return result;
        }
        String cleaned = value.toLowerCase(Locale.ROOT).replaceAll("['’]", "");
        for (String token : cleaned.split("[^a-z0-9]+")) {
            if (!token.isEmpty() && !token.equals("and")) {
                result.add(token);
            }
        }
        return result;
    }

    /**
     * Reduces simple English plurals so "fans" matches "fan" and
     * "batteries" matches "battery".
     */
    public static String stem(String token) {
        if (token.length() > 4 && token.endsWith("ies")) {
            return token.substring(0, token.length() - 3) + "y";
        }
        if (token.length() > 3 && token.endsWith("s")
            && !token.endsWith("ss") && !token.endsWith("us") && !token.endsWith("is")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }

    /**
     * Returns the longest brand word, used to narrow recall candidates in SQL.
     * Returns null when the product has no usable brand.
     */
    public static String brandSearchTerm(String brand) {
        String longest = null;
        for (String token : tokens(brand)) {
            if (token.length() >= 2 && (longest == null || token.length() > longest.length())) {
                longest = token;
            }
        }
        return longest;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Returns a readable location where the whole brand phrase appears,
     * or null when it appears nowhere in the recall.
     */
    private static String findBrandLocation(List<String> brandTokens, RecallCandidate recall) {
        if (brandTokens.isEmpty() || String.join("", brandTokens).length() < 2) {
            return null;
        }
        if (containsPhrase(tokens(recall.title()), brandTokens)) {
            return "recall title";
        }
        for (String productName : safe(recall.productNames())) {
            if (containsPhrase(tokens(productName), brandTokens)) {
                return "recalled product name";
            }
        }
        for (String manufacturer : safe(recall.manufacturerNames())) {
            if (containsPhrase(tokens(manufacturer), brandTokens)) {
                return "recall manufacturer list";
            }
        }
        return null;
    }

    /**
     * Checks whether the phrase's words appear consecutively in the text's words.
     */
    private static boolean containsPhrase(List<String> text, List<String> phrase) {
        for (int start = 0; start + phrase.size() <= text.size(); start++) {
            if (text.subList(start, start + phrase.size()).equals(phrase)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Product name words that must appear in the recall: stemmed, without
     * stopwords, single characters or words that are part of the brand.
     */
    private static List<String> nameKeywords(String productName, List<String> brandTokens) {
        Set<String> brandWords = new HashSet<>();
        for (String token : brandTokens) {
            brandWords.add(stem(token));
        }
        Set<String> keywords = new LinkedHashSet<>();
        for (String token : tokens(productName)) {
            String word = stem(token);
            if (word.length() >= 2 && !STOPWORDS.contains(word) && !brandWords.contains(word)) {
                keywords.add(word);
            }
        }
        return new ArrayList<>(keywords);
    }

    /**
     * Normalized model-number-like tokens found in recall text. Each token is
     * kept whole ("AK396H-MBK" becomes AK396HMBK) and also split at its
     * punctuation (AK396H, MBK), so a model entered without its suffix still matches.
     */
    private static Set<String> modelTokens(String text) {
        Set<String> result = new HashSet<>();
        Matcher matcher = MODEL_TOKEN.matcher(text);
        while (matcher.find()) {
            String token = matcher.group().toUpperCase(Locale.ROOT);
            String compact = token.replaceAll("[^A-Z0-9]", "");
            if (!compact.isEmpty()) {
                result.add(compact);
            }
            for (String part : token.split("[./_-]+")) {
                if (!part.isEmpty()) {
                    result.add(part);
                }
            }
        }
        return result;
    }

    private static String join(String first, String second) {
        return (first == null ? "" : first) + " " + (second == null ? "" : second);
    }

    private static List<String> safe(List<String> values) {
        return values == null ? List.of() : values;
    }
}
