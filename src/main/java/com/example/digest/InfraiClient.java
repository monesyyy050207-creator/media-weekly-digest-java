package com.example.digest;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Small REST client for the two Infrai calls used by the digest workflow. */
public final class InfraiClient {
    // Call-site idiom: infrai.cron.create
    private final HttpClient http = HttpClient.newHttpClient();
    private final String key;
    private final String baseUrl;

    public InfraiClient(String key, String baseUrl) {
        this.key = key;
        this.baseUrl = baseUrl;
    }

    public String createCron(String cronExpr, String taskUrl) throws IOException, InterruptedException {
        String json = "{\"cron_expr\":\"" + escape(cronExpr) + "\",\"task\":\"" + escape(taskUrl) + "\"}";
        return post("/v1/cron/create", json);
    }

    public String publish(String queue, String payload) throws IOException, InterruptedException {
        return post("/v1/queue/publish", "{\"queue\":\"" + escape(queue) + "\",\"payload\":" + payload + "}");
    }

    private String post(String path, String json) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .method("POST", HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String body = response.body();
            if (response.statusCode() == 429 && attempt < 3) {
                Thread.sleep((long) Math.pow(2, attempt) * 250L);
                continue;
            }
            if (response.statusCode() >= 500) {
                throw new IOException("Infrai transport failure: HTTP " + response.statusCode());
            }
            Object envelope = Json.decode(body);
            if (!(envelope instanceof java.util.Map<?, ?>)
                    || !Boolean.TRUE.equals(((java.util.Map<?, ?>) envelope).get("ok"))) {
                throw new IOException("Infrai rejected request: " + body);
            }
            return body;
        }
        throw new IOException("Infrai request retries exhausted");
    }

    private static String escape(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\""); }
}
