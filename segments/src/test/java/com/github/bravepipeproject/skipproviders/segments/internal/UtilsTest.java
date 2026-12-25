package com.github.bravepipeproject.skipproviders.segments.internal;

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
    void withDefaultApiUrlCopiesEverySettingAndLeavesInputUntouched() {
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
                Utils.withDefaultApiUrl(original, "https://example.invalid/api/");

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
    void withDefaultApiUrlKeepsExplicitUrlAndNullSettings() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        settings.apiUrl = "https://custom.invalid/api/";
        assertSame(settings,
                Utils.withDefaultApiUrl(settings, "https://example.invalid/api/"));
        assertNull(Utils.withDefaultApiUrl(null, "https://example.invalid/api/"));
    }

    @Test
    void isEnabledMapsEveryCategoryFlagIncludingHook() {
        final SegmentApiSettings settings = new SegmentApiSettings();
        assertFalse(Utils.isEnabled(SegmentCategory.HOOK, settings));
        assertFalse(Utils.isEnabled(SegmentCategory.PENDING, settings));
        assertFalse(Utils.isEnabled(null, settings));
        assertFalse(Utils.isEnabled(SegmentCategory.HOOK, null));

        settings.includeHookCategory = true;
        settings.includeFillerCategory = true;
        settings.includePreviewCategory = true;
        settings.includeMusicCategory = true;
        settings.includeSelfPromoCategory = true;
        settings.includeHighlightCategory = true;
        settings.includeInteractionCategory = true;
        settings.includeOutroCategory = true;
        settings.includeIntroCategory = true;
        settings.includeSponsorCategory = true;

        for (final SegmentCategory category : new SegmentCategory[]{
                SegmentCategory.SPONSOR, SegmentCategory.INTRO,
                SegmentCategory.OUTRO, SegmentCategory.INTERACTION,
                SegmentCategory.HIGHLIGHT, SegmentCategory.SELF_PROMO,
                SegmentCategory.NON_MUSIC, SegmentCategory.PREVIEW,
                SegmentCategory.FILLER, SegmentCategory.HOOK}) {
            assertTrue(Utils.isEnabled(category, settings), category.name());
        }
    }

    }
