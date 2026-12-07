package com.dbfinalproject.service;

import java.util.ArrayList;
import java.util.Comparator;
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
 *   2. Model number: the product's model number appears in the recall title
 *      or description. If a brand was entered, it must also appear in the recall.
 *   3. Product name: the product name's keywords appear in the recall. With a
 *      brand, the brand and keywords may appear anywhere in the recall,
 *      including its description. Without a brand, the name must have at least
 *      two keywords and they must all appear in the recall title or in one
 *      recalled product name.
 *
 * A brand that was entered but appears nowhere in a recall rules that recall
 * out (except for an exact UPC), and so does a UPC or model number that
 * conflicts with the identifiers a recall lists.
 *
 * This class has no database access so the rules can be unit tested directly.
 */
public class RecallMatcher {

    public static final String RULE_UPC = "UPC";
    public static final String RULE_MODEL_BRAND = "MODEL_BRAND";
    public static final String RULE_MODEL = "MODEL";
    public static final String RULE_NAME_BRAND = "NAME_BRAND";
    public static final String RULE_NAME = "NAME";

    // Shortest identifiers that are specific enough to compare
    private static final int MIN_UPC_DIGITS = 6;
    private static final int MIN_MODEL_LENGTH = 3;

    // Without a brand, stricter limits prevent overly broad matches
    private static final int MIN_BRANDLESS_MODEL_LENGTH = 5;
    private static final int MIN_BRANDLESS_KEYWORDS = 2;

    // Most keywords used to narrow recall candidates in SQL
    private static final int MAX_SEARCH_KEYWORDS = 3;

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
        boolean hasBrand = brandSearchTerm(product.brand()) != null;
        String brandLabel = hasBrand ? product.brand().strip() : "";

        // Rule 1: exact UPC (brand not required)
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

        // A brand that was entered must appear somewhere in the recall
        String brandLocation = hasBrand ? findBrandLocation(brandTokens, recall) : null;
        if (hasBrand && brandLocation == null) {
            return Optional.empty();
        }

        // Rule 2: model number (with the brand when one was entered)
        String recallText = join(recall.title(), recall.description());
        boolean recallListsModels = tokens(recallText).stream().map(RecallMatcher::stem).anyMatch("model"::equals);
        boolean modelFound = !model.isEmpty() && modelTokens(recallText).contains(model);

        if (modelFound && hasBrand) {
            return Optional.of(new MatchResult(recall.recallId(), RULE_MODEL_BRAND,
                "Model number match: model " + product.modelNumber().strip()
                    + " appears in the recall notice, and brand \"" + brandLabel
                    + "\" appears in the " + brandLocation + "."));
        }

        if (modelFound && model.length() >= MIN_BRANDLESS_MODEL_LENGTH) {
            return Optional.of(new MatchResult(recall.recallId(), RULE_MODEL,
                "Model number match: model " + product.modelNumber().strip()
                    + " appears in the recall notice. No brand was entered to confirm it."));
        }

        // Conflicts: an identifier the user entered contradicts the ones this recall lists
        if (!upc.isEmpty() && !recallUpcs.isEmpty()) {
            return Optional.empty();
        }
        if (!model.isEmpty() && recallListsModels) {
            return Optional.empty();
        }

        // Rule 3: product name keywords
        List<String> keywords = nameKeywords(product.productName(), brandTokens);

        if (hasBrand) {
            if (keywords.isEmpty()) {
                return Optional.empty();
            }

            Set<String> titleAndProducts = stems(recall.title());
            for (String productName : safe(recall.productNames())) {
                titleAndProducts.addAll(stems(productName));
            }

            String reasonStart = "Name and brand match: brand \"" + brandLabel + "\" and the keywords "
                + String.join(", ", keywords);

            if (titleAndProducts.containsAll(keywords)) {
                return Optional.of(new MatchResult(recall.recallId(), RULE_NAME_BRAND,
                    reasonStart + " appear in this recall. No UPC or model number confirmed this match."));
            }

            // Description fallback
            Set<String> allWords = new HashSet<>(titleAndProducts);
            allWords.addAll(stems(recall.description()));

            if (allWords.containsAll(keywords)) {
                return Optional.of(new MatchResult(recall.recallId(), RULE_NAME_BRAND,
                    reasonStart + " appear in this recall, partly in its description."
                        + " No UPC or model number confirmed this match."));
            }

            return Optional.empty();
        }

        // Without a brand, only specific names match, within one title or product name
        if (keywords.size() < MIN_BRANDLESS_KEYWORDS) {
            return Optional.empty();
        }

        String nameLocation = null;
        if (stems(recall.title()).containsAll(keywords)) {
            nameLocation = "recall title";
        } else {
            for (String productName : safe(recall.productNames())) {
                if (stems(productName).containsAll(keywords)) {
                    nameLocation = "recalled product name";
                    break;
                }
            }
        }

        if (nameLocation == null) {
            return Optional.empty();
        }

        return Optional.of(new MatchResult(recall.recallId(), RULE_NAME,
            "Name match: the keywords " + String.join(", ", keywords) + " appear in the " + nameLocation
                + ". No brand, UPC or model number was entered to confirm this match."));
    }

    // Normalization (applied the same way to products and recalls)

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

    // Search terms used to narrow recall candidates in SQL

    /**
     * Returns the longest brand word, or null when the product has no usable brand.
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

    /**
     * Search terms for a product without a brand: up to three of its longest name
     * keywords, trimmed to a plural-safe form ("battery" becomes "batter").
     * Returns an empty list when the name is too generic to match on its own.
     */
    public static List<String> keywordSearchTerms(String productName) {
        List<String> keywords = nameKeywords(productName, List.of());
        if (keywords.size() < MIN_BRANDLESS_KEYWORDS) {
            return List.of();
        }
        List<String> terms = new ArrayList<>();
        keywords.stream()
            .sorted(Comparator.comparingInt(String::length).reversed())
            .limit(MAX_SEARCH_KEYWORDS)
            .forEach(word -> terms.add(word.length() > 3 && word.endsWith("y") ? word.substring(0, word.length() - 1) : word));
        return terms;
    }

    /**
     * Search term for a product without a brand: the letters-and-digits parts of
     * its model number joined by the LIKE wildcard, so "ZK-100" becomes "ZK%100"
     * and also finds "ZK 100". Returns null when the model is too short to
     * match on its own.
     */
    public static String modelSearchTerm(String modelNumber) {
        if (normalizeModel(modelNumber).length() < MIN_BRANDLESS_MODEL_LENGTH) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        for (String part : modelNumber.toUpperCase(Locale.ROOT).split("[^A-Z0-9]+")) {
            if (!part.isEmpty()) {
                parts.add(part);
            }
        }
        return String.join("%", parts);
    }

    // Helpers

    /**
     * Returns a readable location where the whole brand phrase appears,
     * or null when it appears nowhere in the recall.
     */
    private static String findBrandLocation(List<String> brandTokens, RecallCandidate recall) {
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
        if (containsPhrase(tokens(recall.description()), brandTokens)) {
            return "recall description";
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
     * Stemmed words of a piece of recall text.
     */
    private static Set<String> stems(String text) {
        Set<String> result = new HashSet<>();
        for (String token : tokens(text)) {
            result.add(stem(token));
        }
        return result;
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
