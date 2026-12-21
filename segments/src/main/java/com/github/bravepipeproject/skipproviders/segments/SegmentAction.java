package com.github.bravepipeproject.skipproviders.segments;

public enum SegmentAction {
    SKIP("skip"),
    POI("poi");

    private final String apiName;

    SegmentAction(final String apiName) {
        this.apiName = apiName;
    }

    public static SegmentAction fromApiName(final String apiName) {
        switch (apiName) {
            case "skip":
                return SegmentAction.SKIP;
            case "poi":
                return SegmentAction.POI;
            default:
                throw new IllegalArgumentException("Invalid API name");
        }
    }

    public String getApiName() {
        return apiName;
    }
}
