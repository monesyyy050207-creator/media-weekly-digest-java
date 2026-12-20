package com.example.digest;

import java.time.LocalDate;
import java.util.List;

/** Runnable command used by a maintainer during cutover. */
public final class DigestApplication {
    public static void main(String[] args) throws Exception {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("Set INFRAI_API_KEY");
        String worker = System.getenv().getOrDefault("DIGEST_WORKER_URL", "https://example.test/digest-worker");
        InfraiClient client = new InfraiClient(key, "https://api.infrai.cc");
        MediaDigestService service = new MediaDigestService(client, worker);
        LocalDate issueDate = args.length > 0 ? LocalDate.parse(args[0]) : LocalDate.now();
        String result = service.scheduleWeeklyDigest(List.of("asset-101", "asset-202"), issueDate);
        System.out.println(result);
        if (args.length > 1) {
            System.out.println(client.publish(args[1], service.deliveryPayload("creator-7", List.of("asset-101"))));
        }
    }
}
