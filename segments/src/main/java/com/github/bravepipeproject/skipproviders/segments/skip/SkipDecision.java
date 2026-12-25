package com.github.bravepipeproject.skipproviders.segments.skip;

import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

/**
 * Result of {@link SkipDecider#decide(VideoSegment[], int, boolean)}:
 * either no skippable segment at the current position ({@link #NONE}) or
 * the matching segment and the seek target it implies.
 */
public final class SkipDecision {

    /** No skippable segment at the queried position. */
    public static final SkipDecision NONE = new SkipDecision(null, -1);

    /** The matching segment, or {@code null} for {@link #NONE}. */
    public final VideoSegment segment;

    /**
     * Seek target in milliseconds: segment end for forward playback,
     * just before segment start for a rewind, clamped to 0.
     * {@code -1} for {@link #NONE}.
     */
    public final int targetMillis;

    SkipDecision(final VideoSegment segment, final int targetMillis) {
        this.segment = segment;
        this.targetMillis = targetMillis;
    }

    public boolean hasSegment() {
        return segment != null;
    }
}
