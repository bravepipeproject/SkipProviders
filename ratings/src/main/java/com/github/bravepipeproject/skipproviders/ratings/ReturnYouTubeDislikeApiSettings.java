package com.github.bravepipeproject.skipproviders.ratings;

/**
 * Settings for {@link ReturnYouTubeDislikeClient}.
 *
 * <p>{@link #apiUrl} may be {@code null} or empty, in which case the
 * client's {@link ReturnYouTubeDislikeClient#DEFAULT_API_URL} is used —
 * the same defaulting rule as the segment providers. A user-supplied
 * URL (for example BravePipe's preference) always wins when set.</p>
 */
public class ReturnYouTubeDislikeApiSettings {
    public String apiUrl;
}
