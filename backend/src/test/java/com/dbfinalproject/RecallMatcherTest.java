package com.dbfinalproject;

import com.dbfinalproject.service.RecallMatcher;
import com.dbfinalproject.service.RecallMatcher.MatchResult;
import com.dbfinalproject.service.RecallMatcher.ProductInfo;
import com.dbfinalproject.service.RecallMatcher.RecallCandidate;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the recall matching rules, using excerpts of real CPSC recalls
 * from the shared catalog (recalls 10930, 8976 and 10720).
 */
class RecallMatcherTest {

    private final RecallMatcher matcher = new RecallMatcher();

    // Recall 10930: lists UPCs and model numbers; brand differs from manufacturer
    private final RecallCandidate halwinFans = new RecallCandidate(10930,
        "Hampton Bay Halwin 52-Inch Ceiling Fans Recalled Due to Impact and Injury Hazards; Manufactured by Youngo Limited",
        "This recall involves Hampton Bay Halwin 52-inch Indoor/Outdoor Ceiling fans with model numbers AK396H-MBK and AK396H-BN. "
            + "The recalled fans come in a matte black finish. "
            + "UPCs \"840059614922\" or \"840059615370\" are printed on the packaging.",
        List.of("Hampton Bay Halwin 52-inch Indoor/Outdoor Ceiling Fans"),
        List.of("Youngo Limited, of Huizhou, China"),
        List.of("840059614922", "840059615370"));

    // Recall 8976: lists UPCs with leading zeros, no model numbers, no manufacturers
    private final RecallCandidate maraFans = new RecallCandidate(8976,
        "King of Fans Recalls Hampton Bay Mara Ceiling Fans Due to Injury Hazard; Sold Exclusively at Home Depot",
        "This recall involves Hampton Bay 54-inch Mara indoor/outdoor ceiling fans.",
        List.of("Hampton Bay 54-inch Mara Indoor/Outdoor Ceiling Fans"),
        List.of(),
        List.of("082392519186", "082392519193", "082392599195"));

    // Recall 10720: brand written with "&", series models only, no UPC on the product
    private final RecallCandidate gasRanges = new RecallCandidate(10720,
        "Free-Standing Professional Gas Ranges Recalled Due to Risk of Burn Hazard; Manufactured by Fisher & Paykel",
        "This recall involves Fisher & Paykel 30, 36 and 48-inch stainless steel gas ranges (RGV3 models).",
        List.of("Fisher & Paykel Gas Ranges"),
        List.of("Fisher & Paykel Appliances (Thailand) Co., Ltd, of Thailand"),
        List.of());

    private ProductInfo product(String name, String brand, String model, String upc) {
        return new ProductInfo(1, name, brand, model, upc);
    }

    private MatchResult assertMatch(ProductInfo product, RecallCandidate recall, String expectedRule) {
        Optional<MatchResult> result = matcher.evaluate(product, recall);
        assertTrue(result.isPresent(), "Expected a match with recall " + recall.recallId());
        assertEquals(recall.recallId(), result.get().recallId());
        assertEquals(expectedRule, result.get().rule());
        assertFalse(result.get().reason().isBlank());
        return result.get();
    }

    private void assertNoMatch(ProductInfo product, RecallCandidate recall) {
        assertTrue(matcher.evaluate(product, recall).isEmpty(), "Expected no match with recall " + recall.recallId());
    }

    // ---- Positive cases ----

    @Test
    void testExactUpcMatch() {
        MatchResult result = assertMatch(product("Ceiling Fan", "Hampton Bay", null, "840059614922"), halwinFans, RecallMatcher.RULE_UPC);
        assertTrue(result.reason().contains("840059614922"));
    }

    @Test
    void testUpcKeepsLeadingZeros() {
        assertMatch(product("Mara Ceiling Fan", "Hampton Bay", null, "082392519186"), maraFans, RecallMatcher.RULE_UPC);
        // Dropping the leading zero is a different UPC
        assertNoMatch(product("Mara Ceiling Fan", null, null, "82392519186"), maraFans);
    }

    @Test
    void testUpcMatchesWithoutBrand() {
        assertMatch(product("Fan", null, null, "0823-9251-9186"), maraFans, RecallMatcher.RULE_UPC);
    }

    @Test
    void testExactModelAndBrandMatch() {
        MatchResult result = assertMatch(product("Halwin Ceiling Fan", "Hampton Bay", "AK396H-MBK", null), halwinFans, RecallMatcher.RULE_MODEL_BRAND);
        assertTrue(result.reason().contains("AK396H-MBK"));
    }

    @Test
    void testModelNormalizationIgnoresCaseSpacesAndDashes() {
        assertMatch(product("Ceiling Fan", "hampton bay", "ak396h mbk", null), halwinFans, RecallMatcher.RULE_MODEL_BRAND);
        assertMatch(product("Ceiling Fan", "Hampton Bay", "AK396H", null), halwinFans, RecallMatcher.RULE_MODEL_BRAND);
    }

    @Test
    void testNormalizedNameAndBrandMatch() {
        assertMatch(product("ceiling fans", "HAMPTON BAY", null, null), halwinFans, RecallMatcher.RULE_NAME_BRAND);
        assertMatch(product("Gas Range", "Fisher and Paykel", null, null), gasRanges, RecallMatcher.RULE_NAME_BRAND);
    }

    @Test
    void testGenericNameAndBrandMatchesMultipleNotices() {
        ProductInfo fan = product("Ceiling Fan", "Hampton Bay", null, null);
        assertMatch(fan, halwinFans, RecallMatcher.RULE_NAME_BRAND);
        assertMatch(fan, maraFans, RecallMatcher.RULE_NAME_BRAND);
    }

    @Test
    void testSpecificNameNarrowsNameAndBrandMatches() {
        ProductInfo halwin = product("Halwin Ceiling Fan", "Hampton Bay", null, null);
        assertMatch(halwin, halwinFans, RecallMatcher.RULE_NAME_BRAND);
        assertNoMatch(halwin, maraFans);
    }

    // ---- Negative cases ----

    @Test
    void testConflictingModelDoesNotMatch() {
        assertNoMatch(product("Halwin Ceiling Fan", "Hampton Bay", "ZZ999", null), halwinFans);
    }

    @Test
    void testConflictingUpcDoesNotFallBackToName() {
        // The product's UPC belongs to recall 10930, so recall 8976 (which lists other UPCs) is ruled out
        assertNoMatch(product("Ceiling Fan", "Hampton Bay", null, "840059614922"), maraFans);
    }

    @Test
    void testSpecificNameWithoutBrandMatches() {
        MatchResult result = assertMatch(product("Ceiling Fan", null, null, null), halwinFans, RecallMatcher.RULE_NAME);
        assertTrue(result.reason().startsWith("Name match"));
        // A blank brand is treated as missing
        assertMatch(product("Ceiling Fan", "   ", "", ""), maraFans, RecallMatcher.RULE_NAME);
    }

    @Test
    void testSingleWordNameWithoutBrandDoesNotMatch() {
        assertNoMatch(product("Fan", null, null, null), halwinFans);
        assertNoMatch(product("Ceiling", null, null, null), maraFans);
    }

    @Test
    void testBrandlessKeywordsMustAppearInTitleOrOneProductName() {
        // "black" appears only in the description, which is too broad without a brand
        assertNoMatch(product("Black Ceiling Fan", null, null, null), halwinFans);
    }

    @Test
    void testDescriptionFallbackWithBrand() {
        MatchResult result = assertMatch(product("Black Ceiling Fan", "Hampton Bay", null, null), halwinFans, RecallMatcher.RULE_NAME_BRAND);
        assertTrue(result.reason().contains("description"));
        assertMatch(product("Stainless Steel Range", "Fisher & Paykel", null, null), gasRanges, RecallMatcher.RULE_NAME_BRAND);
    }

    @Test
    void testBrandFoundOnlyInDescription() {
        RecallCandidate heaters = new RecallCandidate(-1,
            "Space Heaters Recalled Due to Fire Hazard",
            "This recall involves Heatwave brand electric space heaters sold at hardware stores.",
            List.of("Electric Space Heaters"), List.of(), List.of());
        assertMatch(product("Space Heater", "Heatwave", null, null), heaters, RecallMatcher.RULE_NAME_BRAND);
        assertNoMatch(product("Space Heater", "Coldfront", null, null), heaters);
    }

    @Test
    void testEnteredBrandMissingFromRecallPreventsMatch() {
        assertNoMatch(product("Ceiling Fan", "Honeywell", null, null), halwinFans);
        assertNoMatch(product("Ceiling Fan", "Honeywell", "AK396H-MBK", null), halwinFans);
    }

    @Test
    void testBrandAloneDoesNotMatch() {
        assertNoMatch(product("Toaster", "Hampton Bay", null, null), halwinFans);
        assertNoMatch(product("Hampton Bay", "Hampton Bay", null, null), halwinFans);
    }

    @Test
    void testModelWithoutBrandMatches() {
        MatchResult result = assertMatch(product("Fan", null, "AK396H-MBK", null), halwinFans, RecallMatcher.RULE_MODEL);
        assertTrue(result.reason().contains("No brand was entered"));
    }

    @Test
    void testShortModelNeedsBrand() {
        // RGV3 is only 4 characters: enough with a brand, too broad without one
        assertMatch(product("Range", "Fisher & Paykel", "RGV3", null), gasRanges, RecallMatcher.RULE_MODEL_BRAND);
        assertNoMatch(product("Range", null, "RGV3", null), gasRanges);
    }

    @Test
    void testUnrelatedProductDoesNotMatch() {
        ProductInfo coffeeMaker = product("Coffee Maker", "Example Brand", "CM100", "012345678901");
        assertNoMatch(coffeeMaker, halwinFans);
        assertNoMatch(coffeeMaker, maraFans);
        assertNoMatch(coffeeMaker, gasRanges);
    }

    @Test
    void testTooShortIdentifiersAreIgnored() {
        // A 2-character model and a 4-digit UPC are treated as missing,
        // so the product falls back to the name + brand rule
        assertMatch(product("Ceiling Fan", "Hampton Bay", "A1", "1234"), halwinFans, RecallMatcher.RULE_NAME_BRAND);
    }

    @Test
    void testBrandMustAppearAsAWholePhrase() {
        assertNoMatch(product("Ceiling Fan", "Bay Hampton", null, null), halwinFans);
        assertNoMatch(product("Ceiling Fan", "Hamp", null, null), halwinFans);
    }

    // ---- Normalization helpers ----

    @Test
    void testNormalizationHelpers() {
        assertEquals("012345678901", RecallMatcher.normalizeUpc(" 0123-4567-8901 "));
        assertEquals("", RecallMatcher.normalizeUpc("12a"));
        assertEquals("AK396HMBK", RecallMatcher.normalizeModel("ak396h-mbk"));
        assertEquals("", RecallMatcher.normalizeModel("ABCDEF"));
        assertEquals(List.of("fisher", "paykel"), RecallMatcher.tokens("Fisher & Paykel"));
        assertEquals(List.of("childrens", "robes"), RecallMatcher.tokens("Children's Robes"));
        assertEquals("fan", RecallMatcher.stem("fans"));
        assertEquals("battery", RecallMatcher.stem("batteries"));
        assertEquals("glass", RecallMatcher.stem("glass"));
        assertEquals("hampton", RecallMatcher.brandSearchTerm("Hampton Bay"));
        assertNull(RecallMatcher.brandSearchTerm("  "));
        assertEquals(List.of("ceiling", "fan"), RecallMatcher.keywordSearchTerms("Ceiling Fans"));
        assertEquals(List.of("rechargeable", "batter", "pack"), RecallMatcher.keywordSearchTerms("Rechargeable Battery Pack"));
        assertEquals(List.of(), RecallMatcher.keywordSearchTerms("Fan"));
        assertEquals("AK396H%MBK", RecallMatcher.modelSearchTerm("ak396h-mbk"));
        assertEquals("204%77603610", RecallMatcher.modelSearchTerm("204.77603610"));
        assertNull(RecallMatcher.modelSearchTerm("RGV3"));
    }
}
