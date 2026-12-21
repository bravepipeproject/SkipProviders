package com.github.bravepipeproject.skipproviders.segments;

import java.io.Serializable;

public class VideoSegment implements Serializable {
    public String uuid;
    public double startTime;
    public double endTime;
    public SegmentCategory category;
    public SegmentAction action;
    public int serviceId;

    public VideoSegment(final String uuid, final double startTime, final double endTime,
                               final SegmentCategory category,
                               final SegmentAction action,
                               final int serviceId) {
        // NOTE: start/end times are in milliseconds

        this.uuid = uuid;
        this.serviceId = serviceId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.category = category;
        this.action = action;

        // since "highlight" segments are marked with the same start time and end time,
        // increment the end time by 1 second (so it is actually visible on the seekbar)
        if (this.category == SegmentCategory.HIGHLIGHT) {
            this.endTime = this.startTime + 1000;
        }
    }
}
