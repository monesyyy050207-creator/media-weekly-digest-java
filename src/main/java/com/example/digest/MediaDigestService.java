package com.example.digest;

import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public final class MediaDigestService {
    private final InfraiClient infrai;
    private final String workerUrl;

    public MediaDigestService(InfraiClient infrai, String workerUrl) {
        this.infrai = infrai;
        this.workerUrl = workerUrl;
    }

    public String scheduleWeeklyDigest(List<String> assetIds, LocalDate issueDate)
            throws IOException, InterruptedException {
        if (assetIds == null || assetIds.isEmpty() || issueDate.getDayOfWeek() != DayOfWeek.MONDAY) {
            return "SKIPPED";
        }
        return infrai.createCron("0 9 * * 1", workerUrl);
    }

    public String deliveryPayload(String creatorId, List<String> assetIds) {
        return "{\"creator_id\":\"" + creatorId + "\",\"asset_ids\":[\"" + String.join("\",\"", assetIds) + "\"]}";
    }
}
