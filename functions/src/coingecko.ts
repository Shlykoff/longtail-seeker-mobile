import { logger } from "firebase-functions/v2";
import { HttpError } from "./errors";
import { hedged, TtlCache } from "./resilient";
import { num } from "./util";

// The key comes from process.env.COINGECKO_API_KEY (functions/.env written by CI). It never leaves the server.
const BASE = "https://pro-api.coingecko.com/api/v3";

// Latency budget. The app gives up after ~20 s, and a hung upstream connection used to burn two 10 s timeouts in a row
// (seen in production: /holders and /prices answering after 20 s). Now a second attempt races a slow first one.
const ATTEMPT_TIMEOUT_MS = 6_000;
const HEDGE_AFTER_MS = 2_500;
const RETRY_PAUSE_MS = 300;
const MAX_ATTEMPTS = 2;
const SLOW_LOG_MS = 2_500;

const KEEP_STALE_MS = 10 * 60_000; // how long an expired answer stays around for stale-if-error
export const DEFAULT_STALE_MS = KEEP_STALE_MS;

type Query = Record<string, string | number | boolean | undefined>;

// What the cache keeps per URL: the body plus the `total` response header (Coingecko sends it on paged lists).
export interface Cg<T> {
  data: T;
  total: number | null;
}

const cache = new TtlCache<Cg<unknown>>(500, KEEP_STALE_MS);
const inflight = new Map<string, Promise<Cg<unknown>>>();

// Failure worth another attempt (429, 5xx). Anything else that is not an HttpError (timeout, reset) is retried too.
class Retryable extends Error {
  status: number;
  constructor(status: number) {
    super(`upstream ${status}`);
    this.status = status;
  }
}

// GET with an in-memory TTL cache, in-flight de-duplication and stale-if-error.
// staleMs: how old an expired answer may be when the upstream fails. 0 = never serve old data (the alert checker).
export async function cg<T>(path: string, query: Query = {}, ttlMs = 60_000, staleMs = DEFAULT_STALE_MS): Promise<T> {
  return (await cgMeta<T>(path, query, ttlMs, staleMs)).data;
}

// Same as cg, plus the `total` header: how many rows exist across all pages (null when the endpoint does not send it).
export async function cgMeta<T>(path: string, query: Query = {}, ttlMs = 60_000, staleMs = DEFAULT_STALE_MS): Promise<Cg<T>> {
  const url = new URL(BASE + path);
  for (const k of Object.keys(query).sort()) {
    const v = query[k];
    if (v !== undefined) url.searchParams.set(k, String(v));
  }
  const key = url.pathname + url.search;

  const hit = cache.get(key);
  if (hit && hit.staleForMs === 0) return hit.value as Cg<T>;
  const pending = inflight.get(key);
  if (pending) return pending as Promise<Cg<T>>;

  const p = request<T>(url)
    .then(
      (v) => {
        cache.set(key, v, ttlMs);
        return v;
      },
      (e) => {
        if (hit && hit.staleForMs <= staleMs) {
          logger.warn("coingecko failed, serving stale", { path: url.pathname, staleForMs: hit.staleForMs });
          return hit.value as Cg<T>;
        }
        throw e;
      },
    )
    .finally(() => inflight.delete(key));
  inflight.set(key, p);
  return p;
}

async function once<T>(url: URL, apiKey: string, signal: AbortSignal): Promise<Cg<T>> {
  const res = await fetch(url, {
    headers: { accept: "application/json", "x-cg-pro-api-key": apiKey },
    signal: AbortSignal.any([signal, AbortSignal.timeout(ATTEMPT_TIMEOUT_MS)]),
  });
  if (res.ok) return { data: (await res.json()) as T, total: num(res.headers.get("total")) };
  if (res.status === 404) throw new HttpError(404, "not_found", "Not found.");
  if (res.status === 401 || res.status === 403) {
    logger.warn("coingecko refused", { path: url.pathname, status: res.status });
    throw new HttpError(502, "upstream_forbidden", "Data source refused the request.");
  }
  if (res.status === 429 || res.status >= 500) throw new Retryable(res.status);
  throw new HttpError(502, "upstream_error", "Data source error.");
}

async function request<T>(url: URL): Promise<Cg<T>> {
  const apiKey = process.env.COINGECKO_API_KEY;
  if (!apiKey) throw new HttpError(500, "server_misconfigured", "Server is not configured.");

  const t0 = Date.now();
  let attempts = 0;
  try {
    const v = await hedged<Cg<T>>(
      (_n, signal) => {
        attempts++;
        return once<T>(url, apiKey, signal);
      },
      { maxAttempts: MAX_ATTEMPTS, hedgeAfterMs: HEDGE_AFTER_MS, retryPauseMs: RETRY_PAUSE_MS, isFinal: (e) => e instanceof HttpError },
    );
    const ms = Date.now() - t0;
    if (attempts > 1 || ms > SLOW_LOG_MS) logger.warn("coingecko slow", { path: url.pathname, ms, attempts });
    return v;
  } catch (e) {
    if (e instanceof HttpError) throw e;
    const busy = e instanceof Retryable;
    logger.warn("coingecko failed", { path: url.pathname, ms: Date.now() - t0, attempts, reason: busy ? `status ${(e as Retryable).status}` : e instanceof Error ? e.name : "unknown" });
    throw busy
      ? new HttpError(503, "upstream_busy", "Data source is busy, try again.")
      : new HttpError(503, "upstream_unreachable", "Data source is unreachable.");
  }
}
