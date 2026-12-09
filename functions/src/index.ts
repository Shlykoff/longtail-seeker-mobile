import { setGlobalOptions } from "firebase-functions/v2";
import { onRequest } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { handleRequest } from "./http";
import { runAlertCheck } from "./scheduler";

// Cap instances: bounds cost and keeps us far below Coingecko's rate limit.
setGlobalOptions({ region: "us-central1", maxInstances: 5 });

// Public JSON API for the Android app. The Coingecko key stays here (process.env.COINGECKO_API_KEY).
export const api = onRequest({ invoker: "public", cors: false, timeoutSeconds: 30, memory: "256MiB" }, async (req, res) => {
  const out = await handleRequest({
    method: req.method,
    url: req.url,
    headers: req.headers,
    body: req.body,
    ip: req.ip ?? "",
  });
  res.set("Cache-Control", "no-store");
  res.status(out.status).json(out.body);
});

// The single Cloud Scheduler job: checks every active alert and sends pushes.
export const checkAlerts = onSchedule(
  { schedule: "every 1 minutes", timeoutSeconds: 60, memory: "256MiB", maxInstances: 1 },
  async () => {
    await runAlertCheck();
  },
);
