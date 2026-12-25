package com.github.bravepipeproject.skipproviders.segments.skip;

import com.github.bravepipeproject.skipproviders.segments.SegmentAction;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

/**
 * Pure skip-decision logic shared by players: finds the {@code SKIP}
 * segment containing the current playback position and computes the seek
 * target for forward playback or a rewind.
 *
 * <p>Only segments with {@link SegmentAction#SKIP} are eligible;
 * POI/highlight segments are never auto-skipped. Segment bounds are
 * inclusive. The result carries the matching segment (so the host can
 * show a category toast) and the exact target the players used before
 * this was extracted: {@code ceil(endTime)} forward,
 * {@code ceil(startTime) - 1} on rewind, both clamped to 0.</p>
 *
 * <p>Loop prevention (remembering the last seek target) remains host
 * state; chain grouping and per-category modes are not part of this
 * helper.</p>
 */
public final class SkipDecider {

    private SkipDecider() {
    }

    /**
     * @param segments       the video's segments (may be null)
     * @param progressMillis current playback position in milliseconds
     * @param isRewind       true when the player moved backwards
     * @return the decision, never null; {@link SkipDecision#NONE} when no
     *         SKIP segment contains the position
     */
    public static SkipDecision decide(final VideoSegment[] segments,
                                      final int progressMillis,
                                      final boolean isRewind) {
        if (segments == null) {
            return SkipDecision.NONE;
        }
        for (final VideoSegment segment : segments) {
            if (segment == null || segment.action != SegmentAction.SKIP) {
                continue;
            }
            if (progressMillis < segment.startTime || progressMillis > segment.endTime) {
                continue;
            }
            int target = isRewind
                    ? (int) Math.ceil(segment.startTime) - 1
                    : (int) Math.ceil(segment.endTime);
            if (target < 0) {
                target = 0;
            }
            return new SkipDecision(segment, target);
        }
        return SkipDecision.NONE;
    }
}
