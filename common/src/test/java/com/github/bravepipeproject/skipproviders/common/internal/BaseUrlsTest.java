package com.github.bravepipeproject.skipproviders.common.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class BaseUrlsTest {

@Test
    void normalizeBaseUrlTrimsSlashesAndFallsBackToDefault() {
        assertEquals("https://default.invalid/api/",
                BaseUrls.normalizeBaseUrl(null, "https://default.invalid/api/"));
        assertEquals("https://default.invalid/api/",
                BaseUrls.normalizeBaseUrl("   ", "https://default.invalid/api/"));
        assertEquals("https://custom.invalid/api/",
                BaseUrls.normalizeBaseUrl("  https://custom.invalid/api/// ",
                        "https://default.invalid/api/"));
        assertEquals("https://custom.invalid/",
                BaseUrls.normalizeBaseUrl("https://custom.invalid", "https://default.invalid/api/"));
        assertNull(BaseUrls.normalizeBaseUrl(null, null));
    }
}
