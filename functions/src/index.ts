import { setGlobalOptions } from "firebase-functions/v2";
import { gzipSync } from "node:zlib";
import { logger } from "firebase-functions/v2";
import { onRequest } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { handleRequest } from "./http";
import { runAlertCheck } from "./scheduler";

// Cap instances: bounds cost and keeps us far below Coingecko's rate limit.
setGlobalOptions({ region: "us-central1", maxInstances: 5 });

// Public JSON API for the Android app. The Coingecko key stays here (process.env.COINGECKO_API_KEY).
const SLOW_REQUEST_MS = 3_000;
const GZIP_MIN_BYTES = 1_024;

export const api = onRequest({ invoker: "public", cors: false, timeoutSeconds: 30, memory: "256MiB" }, async (req, res) => {
  const t0 = Date.now();
  const out = await handleRequest({
    method: req.method,
    url: req.url,
    headers: req.headers,
    body: req.body,
    ip: req.ip ?? "",
  });
  res.set("Cache-Control", "no-store");
  // The platform does not compress for us; JSON shrinks ~5x and mobile links feel it.
  const json = Buffer.from(JSON.stringify(out.body));
  res.status(out.status).set("Content-Type", "application/json; charset=utf-8").set("Vary", "Accept-Encoding");
  if (json.length >= GZIP_MIN_BYTES && /\bgzip\b/.test(String(req.headers["accept-encoding"] ?? ""))) {
    res.set("Content-Encoding", "gzip").send(gzipSync(json));
  } else {
    res.send(json);
  }
  const ms = Date.now() - t0;
  if (ms > SLOW_REQUEST_MS) logger.warn("slow request", { method: req.method, path: req.path, status: out.status, ms });
});

// The single Cloud Scheduler job: checks every active alert and sends pushes.
export const checkAlerts = onSchedule(
  { schedule: "every 1 minutes", timeoutSeconds: 60, memory: "256MiB", maxInstances: 1 },
  async () => {
    const warm = keepApiWarm();
    await runAlertCheck();
    await warm;
  },
);

// The api function scales to zero, and a cold start costs the user ~3 s on their first tap. This job already runs every minute,
// so it pings the api (free, no new Scheduler job): an instance stays alive and its Firestore connection stays open.
async function keepApiWarm(): Promise<void> {
  const project = process.env.GCLOUD_PROJECT;
  if (!project) return;
  await fetch(`https://us-central1-${project}.cloudfunctions.net/api/v1/warmup`, { signal: AbortSignal.timeout(8_000) }).catch(() => undefined);
}
