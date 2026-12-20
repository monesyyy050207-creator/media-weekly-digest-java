package com.example.digest;

import java.time.LocalDate;
import java.util.List;

public final class MediaDigestServiceTest {
    public static void main(String[] args) throws Exception {
        MediaDigestService service = new MediaDigestService(null, "https://worker.test/digest");
        String skipped = service.scheduleWeeklyDigest(List.of(), LocalDate.of(2026, 9, 14));
        if (!"SKIPPED".equals(skipped)) throw new AssertionError("empty ingestion must skip delivery");
        String payload = service.deliveryPayload("creator-7", List.of("a1", "a2"));
        if (!payload.contains("creator-7") || !payload.contains("a2")) throw new AssertionError("payload missing creator/assets");
        System.out.println("business decision test passed");
    }
}
