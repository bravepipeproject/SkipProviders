package com.github.bravepipeproject.skipproviders.segments.skip;

import com.github.bravepipeproject.skipproviders.segments.SegmentAction;
import com.github.bravepipeproject.skipproviders.segments.SegmentCategory;
import com.github.bravepipeproject.skipproviders.segments.VideoSegment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SkipDeciderTest {

    private static VideoSegment segment(final double start, final double end,
                                               final SegmentCategory category,
                                               final SegmentAction action) {
        return new VideoSegment("uuid", start, end, category, action, 0);
    }

    @Test
    void noSegmentsOrNoMatchReturnsNone() {
        assertFalse(SkipDecider.decide(null, 1000, false).hasSegment());

        final VideoSegment[] segments = {
                segment(1000.0, 2000.0, SegmentCategory.SPONSOR, SegmentAction.SKIP)
        };
        final SkipDecision before = SkipDecider.decide(segments, 999, false);
        assertFalse(before.hasSegment());
        assertEquals(-1, before.targetMillis);
        assertFalse(SkipDecider.decide(segments, 2001, false).hasSegment());
    }

    @Test
    void forwardSkipTargetsCeilOfEndAndIncludesBounds() {
        final VideoSegment sponsor =
                segment(1000.2, 2000.0, SegmentCategory.SPONSOR, SegmentAction.SKIP);
        final VideoSegment[] segments = {sponsor};

        final SkipDecision atStart = SkipDecider.decide(segments, 1001, false);
        assertTrue(atStart.hasSegment());
        assertSame(sponsor, atStart.segment);
        assertEquals(2000, atStart.targetMillis);

        final SkipDecision atEnd = SkipDecider.decide(segments, 2000, false);
        assertTrue(atEnd.hasSegment());
        assertEquals(2000, atEnd.targetMillis);
    }

    @Test
    void rewindTargetsBeforeStartAndClampsToZero() {
        final VideoSegment[] normal = {
                segment(1000.2, 2000.0, SegmentCategory.SPONSOR, SegmentAction.SKIP)
        };
        final SkipDecision rewind = SkipDecider.decide(normal, 1500, true);
        assertTrue(rewind.hasSegment());
        assertEquals(1000, rewind.targetMillis);

        final VideoSegment[] atStart = {
                segment(0.0, 500.0, SegmentCategory.INTRO, SegmentAction.SKIP)
        };
        assertEquals(0, SkipDecider.decide(atStart, 100, true).targetMillis);
        final VideoSegment[] tinyStart = {
                segment(0.2, 500.0, SegmentCategory.INTRO, SegmentAction.SKIP)
        };
        assertEquals(0, SkipDecider.decide(tinyStart, 100, true).targetMillis);
    }

    @Test
    void ignoresPoiAndNullEntriesAndFindsLaterSkipSegment() {
        final VideoSegment highlight =
                segment(1000.0, 2000.0, SegmentCategory.HIGHLIGHT, SegmentAction.POI);
        final VideoSegment skip =
                segment(1500.0, 3000.0, SegmentCategory.SELF_PROMO, SegmentAction.SKIP);
        final VideoSegment[] segments = {null, highlight, skip};

        final SkipDecision decision = SkipDecider.decide(segments, 1600, false);
        assertTrue(decision.hasSegment());
        assertSame(skip, decision.segment);

        assertFalse(SkipDecider.decide(new VideoSegment[]{highlight}, 1500, false)
                .hasSegment());
    }
}
