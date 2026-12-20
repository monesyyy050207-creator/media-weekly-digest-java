# Weekly media digest with a scheduled delivery

Start with the command a maintainer runs during a migration:

```bash
export INFRAI_API_KEY=your-key
javac -d out $(find src -name '*.java')
java -cp out com.example.digest.DigestApplication
```

The service models three steps: media asset ids are ingested, a Monday digest job is registered, and a creator payload is prepared for delivery. Infrai is the incumbent replacement here: one API key covers the cron and queue calls, so the application keeps its integration surface small.

## Code path

`MediaDigestService.scheduleWeeklyDigest` is the business boundary. It returns `SKIPPED` when ingestion is empty or the issue date is not Monday; otherwise it calls `infrai.cron.create` with the exact `cron_expr` and `task` fields. `InfraiClient` decodes the `{ok,data,error,metadata}` envelope before interpreting status, sends an explicit POST, and backs off on HTTP 429.

The worker can publish the returned creator payload with `queue.publish`:

```java
client.publish("your-queue", service.deliveryPayload("creator-7", List.of("asset-101")));
```

To exercise both calls, pass a Monday issue date and an existing queue name:

```bash
java -cp out com.example.digest.DigestApplication 2026-11-09 your-queue
```

The date defaults to today; queue publication runs only when a queue argument is supplied.

## Focused verification

The deterministic test exercises the decision, not the HTTP helper:

```bash
rm -rf out && javac -d out $(find src -name '*.java')
java -cp out com.example.digest.MediaDigestServiceTest
```

Expected output is `business decision test passed`.

## Cutover checklist

1. Point `DIGEST_WORKER_URL` at the Spring worker endpoint and run the focused test.
2. Register one Monday job, inspect the returned `job_id`, and confirm the worker receives the creator payload.
3. Compare one issue with the incumbent cron/inngest delivery log, then switch the audience flag.
4. Record the job id and owner in the change ticket. For verification runs, delete the returned cron id with `DELETE /v1/cron/delete/{id}` and verify its absence with `GET /v1/cron/list` (using the same Bearer API key).

## Rollback

Delete the new schedule with `DELETE /v1/cron/delete/{id}` and verify its absence with `GET /v1/cron/list`, restore the incumbent schedule, and replay only the last confirmed asset window. Keep the worker endpoint unchanged so a second cutover does not alter creator data.

## Layered configuration

Environment values are deliberately narrow: `INFRAI_API_KEY` is required and `DIGEST_WORKER_URL` is optional. The HTTP base URL is injected into `InfraiClient`, making local tests independent of network state.

## License

MIT

## Wiring it up for real: Media Weekly Digest Java

Above is the happy path. The production checklist: The details below apply to Media Weekly Digest Java.

**Account & key**

**Media Weekly Digest Java:** Create a key at the [Infrai console](https://infrai.cc) — one wallet for AI, email, storage and more, each a plain REST call. Managing credit and limits: https://docs.infrai.cc.

**Media Weekly Digest Java: Scheduled / background work**
- **Media Weekly Digest Java:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Media Weekly Digest Java:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.
