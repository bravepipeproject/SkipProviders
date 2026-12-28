package com.github.bravepipeproject.skipproviders.segments.internal;

import com.github.bravepipeproject.skipproviders.common.Fetcher;
import com.github.bravepipeproject.skipproviders.segments.SegmentFetchResult;
import com.github.bravepipeproject.skipproviders.segments.SegmentApiSettings;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UtilsTest {

    @Test
    void withNormalizedApiUrlCopiesEverySettingAndLeavesInputUntouched() {
        final SegmentApiSettings original = new SegmentApiSettings();
        original.userId = "user-1";
        original.includeSponsorCategory = true;
        original.includeIntroCategory = true;
        original.includeOutroCategory = true;
        original.includeInteractionCategory = true;
        original.includeHighlightCategory = true;
        original.includeSelfPromoCategory = true;
        original.includeMusicCategory = true;
        original.includePreviewCategory = true;
        original.includeFillerCategory = true;
        original.includeHookCategory = true;

        final SegmentApiSettings copy =
                Utils.withNormalizedApiUrl(original, "https://example.invalid/api/");

        assertNotNull(copy);
        assertEquals("https://example.invalid/api/", copy.apiUrl);
        assertNull(original.apiUrl);
        assertEquals("user-1", copy.userId);
        assertTrue(copy.includeSponsorCategory);
        assertTrue(copy.includeIntroCategory);
        assertTrue(copy.includeOutroCategory);
        assertTrue(copy.includeInteractionCategory);
        assertTrue(copy.includeHighlightCategory);
        assertTrue(copy.includeSelfPromoCategory);
        assertTrue(copy.includeMusicCategory);
        assertTrue(copy.includePreviewCategory);
        assertTrue(copy.includeFillerCategory);
        assertTrue(copy.includeHookCategory);
    }

    @Test
    void withNormalizedApiUrlNormalizesSuppliedUrlWithoutTouchingInput() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.apiUrl = "https://custom.invalid";

        final SegmentApiSettings copy =
                Utils.withNormalizedApiUrl(settings, "https://example.invalid/api/");

        assertEquals("https://custom.invalid/api/", copy.apiUrl);
        assertEquals("https://custom.invalid", settings.apiUrl);
    }

    @Test
    void withNormalizedApiUrlKeepsAlreadyNormalizedUrlAndNullSettings() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.apiUrl = "https://custom.invalid/api/";
        assertSame(settings,
                Utils.withNormalizedApiUrl(settings, "https://example.invalid/api/"));
        assertNull(Utils.withNormalizedApiUrl(null, "https://example.invalid/api/"));
    }

    @Test
    void isEnabledMapsEveryCategoryFlagIncludingHook() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        assertFalse(Utils.isEnabled(SegmentCategory.HOOK, settings));
        assertFalse(Utils.isEnabled(SegmentCategory.PENDING, settings));
        assertFalse(Utils.isEnabled(null, settings));
        assertFalse(Utils.isEnabled(SegmentCategory.HOOK, null));
        assertFalse(Utils.hasEnabledCategory(settings));
        assertFalse(Utils.hasEnabledCategory(null));

        settings.includeHookCategory = true;
        assertTrue(Utils.hasEnabledCategory(settings));
        settings.includeHookCategory = false;
        settings.includeFillerCategory = true;
        assertTrue(Utils.hasEnabledCategory(settings));
        settings.includePreviewCategory = true;
        settings.includeMusicCategory = true;
        settings.includeSelfPromoCategory = true;
        settings.includeHighlightCategory = true;
        settings.includeInteractionCategory = true;
        settings.includeOutroCategory = true;
        settings.includeIntroCategory = true;
        settings.includeSponsorCategory = true;
        settings.includeHookCategory = true;

        for (final SegmentCategory category : new SegmentCategory[]{
                SegmentCategory.SPONSOR, SegmentCategory.INTRO,
                SegmentCategory.OUTRO, SegmentCategory.INTERACTION,
                SegmentCategory.HIGHLIGHT, SegmentCategory.SELF_PROMO,
                SegmentCategory.NON_MUSIC, SegmentCategory.PREVIEW,
                SegmentCategory.FILLER, SegmentCategory.HOOK}) {
            assertTrue(Utils.isEnabled(category, settings), category.name());
        }
    }

    
    @Test
    void normalizeSegmentApiUrlAddsMissingApiSuffix() {
        assertEquals("https://default.invalid/api/",
                Utils.normalizeSegmentApiUrl(null, "https://default.invalid/api/"));
        assertEquals("https://custom.invalid/api/",
                Utils.normalizeSegmentApiUrl("https://custom.invalid",
                        "https://default.invalid/api/"));
        assertEquals("https://custom.invalid/api/",
                Utils.normalizeSegmentApiUrl("https://custom.invalid/api",
                        "https://default.invalid/api/"));
        assertEquals("https://custom.invalid/api/",
                Utils.normalizeSegmentApiUrl("https://custom.invalid/api///",
                        "https://default.invalid/api/"));
        assertEquals("https://custom.invalid/v2/api/",
                Utils.normalizeSegmentApiUrl("https://custom.invalid/v2",
                        "https://default.invalid/api/"));
        assertNull(Utils.normalizeSegmentApiUrl(null, null));
    }

    @Test
    void validateFetchInputsReportsDisabledAndInvalidInputs() {
        final SegmentApiSettings none = new SegmentApiSettings();
        final SegmentApiSettings enabled = new SegmentApiSettings();
        enabled.includeSponsorCategory = true;
        final Fetcher fetcher = new Fetcher() {
            @Override
            public String get(final String url) {
                return "[]";
            }

            @Override
            public String post(final String url) {
                return "{}";
            }
        };

        assertEquals(SegmentFetchResult.Status.DISABLED,
                Utils.validateFetchInputs(none, "vid", fetcher).status);
        assertEquals(SegmentFetchResult.Status.FAILED,
                Utils.validateFetchInputs(enabled, null, fetcher).status);
        assertEquals(SegmentFetchResult.Status.FAILED,
                Utils.validateFetchInputs(enabled, "vid", null).status);
        assertNull(Utils.validateFetchInputs(enabled, "vid", fetcher));
    }
}
