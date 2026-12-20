package com.example.digest;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

public final class InfraiClientTest {
    public static void main(String[] args) throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/cron/create", exchange -> {
            int call = calls.incrementAndGet();
            String body = call == 1 ? "{\"ok\":false,\"error\":{\"code\":\"RATE_LIMITED\"}}"
                    : "{\n \"data\": {\"values\": [null, 1.2e3, true]}, \"o\\u006b\" : true }";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(call == 1 ? 429 : 200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/v1/queue/publish", exchange -> {
            calls.incrementAndGet();
            byte[] bytes = "{\"ok\": false,\"data\": {\"ok\":true}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(429, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            InfraiClient client = new InfraiClient("test", "http://127.0.0.1:" + server.getAddress().getPort());
            client.createCron("0 9 * * 1", "https://example.test/worker");
            if (calls.get() != 2) throw new AssertionError("429 error envelope must retry");
            calls.set(0);
            try {
                client.publish("test", "{}");
                throw new AssertionError("exhausted 429 must fail");
            } catch (IOException expected) {
                if (calls.get() != 4) throw new AssertionError("must cap retries at four requests");
            }
            for (String invalid : new String[]{"{\"ok\":true} garbage", "{\"ok\":true,}", "{\"ok\":tru}", "[01]"}) {
                try { Json.decode(invalid); throw new AssertionError("accepted invalid JSON"); }
                catch (IOException expected) { }
            }
            System.out.println("HTTP envelope and retry tests passed");
        } finally { server.stop(0); }
    }
}
