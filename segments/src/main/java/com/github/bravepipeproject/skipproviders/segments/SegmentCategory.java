package com.github.bravepipeproject.skipproviders.segments;

public enum SegmentCategory {
    SPONSOR("sponsor"),
    INTRO("intro"),
    OUTRO("outro"),
    INTERACTION("interaction"),
    HIGHLIGHT("poi_highlight"),
    SELF_PROMO("selfpromo"),
    NON_MUSIC("music_offtopic"),
    PREVIEW("preview"),
    FILLER("filler"),
    HOOK("hook"),
    PENDING("pending");

    private final String apiName;

    SegmentCategory(final String apiName) {
        this.apiName = apiName;
    }

    public static SegmentCategory fromApiName(final String apiName) {
        switch (apiName) {
            case "sponsor":
                return SegmentCategory.SPONSOR;
            case "intro":
                return SegmentCategory.INTRO;
            case "outro":
                return SegmentCategory.OUTRO;
            case "interaction":
                return SegmentCategory.INTERACTION;
            case "poi_highlight":
                return SegmentCategory.HIGHLIGHT;
            case "selfpromo":
                return SegmentCategory.SELF_PROMO;
            case "music_offtopic":
                return SegmentCategory.NON_MUSIC;
            case "preview":
                return SegmentCategory.PREVIEW;
            case "filler":
                return SegmentCategory.FILLER;
            case "hook":
                return SegmentCategory.HOOK;
            default:
                throw new IllegalArgumentException("Invalid API name");
        }
    }

    public String getApiName() {
        return apiName;
    }
}
