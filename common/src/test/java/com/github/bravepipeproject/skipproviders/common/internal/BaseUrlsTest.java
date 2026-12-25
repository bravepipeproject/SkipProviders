package com.github.bravepipeproject.skipproviders.common.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BaseUrlsTest {

@Test
    void normalizeBaseUrlAppendsSlashAndFallsBackToDefault() {
        assertEquals("https://default.invalid/api/",
                BaseUrls.normalizeBaseUrl(null, "https://default.invalid/api/"));
        assertEquals("https://default.invalid/api/",
                BaseUrls.normalizeBaseUrl("", "https://default.invalid/api/"));
        assertEquals("https://custom.invalid/api/",
                BaseUrls.normalizeBaseUrl("https://custom.invalid/api", "https://default.invalid/api/"));
    }
}
