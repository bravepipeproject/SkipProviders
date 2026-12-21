package com.github.bravepipeproject.skipproviders.ratings;

import java.io.Serializable;

/**
 * Estimated like/dislike counts for one video from the
 * ReturnYouTubeDislike database. Field-for-field the model from
 * TubularExtractor's {@code returnyoutubedislike} package.
 */
public class ReturnYouTubeDislikeInfo implements Serializable {
    public long likes;
    public long dislikes;
    public double rating;
    public long viewCount;
    public boolean deleted;

    public ReturnYouTubeDislikeInfo(final long likes, final long dislikes, final double rating,
                                    final long viewCount, final boolean deleted) {
        this.likes = likes;
        this.dislikes = dislikes;
        this.rating = rating;
        this.viewCount = viewCount;
        this.deleted = deleted;
    }
}
