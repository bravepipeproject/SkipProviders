package com.github.bravepipeproject.skipproviders.segments;

import com.github.bravepipeproject.skipproviders.segments.internal.Utils;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.exceptions.AntiBotException;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfo;
import org.schabi.newpipe.extractor.utils.Utils;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;

public final class SponsorBlockProtocolClient {

    private SponsorBlockProtocolClient() {
    }

    public static VideoSegment[] getSegments(final StreamExtractor extractor,
                                                    final SegmentApiSettings apiSettings)
            throws UnsupportedEncodingException, ParsingException {
        if (!extractor.getService().getServiceInfo()
                .getMediaCapabilities()
                .contains(StreamingService.ServiceInfo.MediaCapability.SPONSORBLOCK)) {
            return new VideoSegment[0];
        }

        String videoId = extractor.getId();
        videoId = videoId.split("\\?")[0];

        final ArrayList<String> categoryParamList = new ArrayList<>();

        if (apiSettings.includeSponsorCategory) {
            categoryParamList.add(SegmentCategory.SPONSOR.getApiName());
        }
        if (apiSettings.includeIntroCategory) {
            categoryParamList.add(SegmentCategory.INTRO.getApiName());
        }
        if (apiSettings.includeOutroCategory) {
            categoryParamList.add(SegmentCategory.OUTRO.getApiName());
        }
        if (apiSettings.includeInteractionCategory) {
            categoryParamList.add(SegmentCategory.INTERACTION.getApiName());
        }
        if (apiSettings.includeHighlightCategory) {
            categoryParamList.add(SegmentCategory.HIGHLIGHT.getApiName());
        }
        if (apiSettings.includeSelfPromoCategory) {
            categoryParamList.add(SegmentCategory.SELF_PROMO.getApiName());
        }
        if (apiSettings.includeMusicCategory) {
            categoryParamList.add(SegmentCategory.NON_MUSIC.getApiName());
        }
        if (apiSettings.includePreviewCategory) {
            categoryParamList.add(SegmentCategory.PREVIEW.getApiName());
        }

        if (apiSettings.includeFillerCategory) {
            categoryParamList.add(SegmentCategory.FILLER.getApiName());
        }

        if (categoryParamList.isEmpty()) {
            return new VideoSegment[0];
        }

        final String categoryParams = Utils.encodeUrlUtf8(
                "[\"" + String.join("\",\"", categoryParamList) + "\"]");

        final String actionParams = Utils.encodeUrlUtf8("[\"skip\",\"poi\"]");

        final String videoIdHash;
        try {
            videoIdHash = Utils.toSha256(videoId);
        } catch (NoSuchAlgorithmException e) {
            return new VideoSegment[0];
        }

        final String apiUrl = getApiUrl(extractor.getServiceId());
        final String url = apiUrl + "skipSegments/" + videoIdHash.substring(0, 4)
                + "?categories=" + categoryParams
                + "&actionTypes=" + actionParams
                + "&userAgent=Mozilla/5.0";

        JsonArray responseArray = null;

        try {
            final String responseBody = NewPipe.getDownloader().get(url).responseBody();

            responseArray = JsonParser.array().from(responseBody);
        } catch (AntiBotException | IOException | JsonParserException e) {
            // ignored
        }

        if (responseArray == null) {
            return new VideoSegment[0];
        }

        final ArrayList<VideoSegment> result = new ArrayList<>();

        for (final Object obj1 : responseArray) {
            final JsonObject jObj1 = (JsonObject) obj1;

            final String responseVideoId = jObj1.getString("videoID");
            if (!responseVideoId.equals(videoId)) {
                continue;
            }

            final JsonArray segmentArray = (JsonArray) jObj1.get("segments");
            if (segmentArray == null) {
                continue;
            }

            for (final Object obj2 : segmentArray) {
                final JsonObject jObj2 = (JsonObject) obj2;

                final JsonArray segmentInfo = (JsonArray) jObj2.get("segment");
                if (segmentInfo == null) {
                    continue;
                }

                final String uuid = jObj2.getString("UUID");
                final double startTime = segmentInfo.getDouble(0) * 1000;
                final double endTime = segmentInfo.getDouble(1) * 1000;
                final String category = jObj2.getString("category");
                final String action = jObj2.getString("actionType");

                final VideoSegment sponsorBlockSegment =
                        new VideoSegment(uuid, startTime, endTime,
                                SegmentCategory.fromApiName(category),
                                SegmentAction.fromApiName(action),
                                extractor.getServiceId());
                result.add(sponsorBlockSegment);
            }
        }

        return result.toArray(new VideoSegment[0]);
    }

    public static Response submitVideoSegment(
            final StreamInfo streamInfo,
            final VideoSegment segment,
            final String apiUrl,
            final String userId)
            throws IOException, AntiBotException {
        if (segment.category == SegmentCategory.PENDING) {
            return null;
        }


        String videoId = streamInfo.getId();
        videoId = videoId.split("\\?")[0];

        final String actionType = segment.category == SegmentCategory.HIGHLIGHT
                ? "poi"
                : "skip";

        final double startInSeconds = segment.startTime / 1000.0;
        final double endInSeconds = segment.category == SegmentCategory.HIGHLIGHT
                ? startInSeconds
                : segment.endTime / 1000.0;

        final String url = apiUrl + "skipSegments?"
                + "videoID=" + videoId
                + "&startTime=" + startInSeconds
                + "&endTime=" + endInSeconds
                + "&category=" + segment.category.getApiName()
                + "&userID=" + userId
                + "&userAgent=PipePipe/1.1.0"
                + "&actionType=" + actionType;
        return NewPipe.getDownloader().post(url, null, new byte[0]);
    }

    public static Response submitVideoSegmentVote(final String uuid,
                                                          final String apiUrl,
                                                          final int vote,
                                                          final String userId)
            throws IOException, AntiBotException {
        final String url = apiUrl + "voteOnSponsorTime?"
                + "UUID=" + uuid
                + "&userID=" + userId
                + "&type=" + vote;

        return NewPipe.getDownloader().post(url, null, new byte[0]);
    }

    public static String getApiUrl(StreamInfo streamInfo) {
        return getApiUrl(streamInfo.getServiceId());
    }

    public static String getApiUrl(int serviceId) {
        if (serviceId == ServiceList.YouTube.getServiceId()) {
            return "https://sponsor.ajay.app/api/";
        }
        throw new IllegalArgumentException("SponsorBlock is not supported for service " + serviceId);
    }
}
