import { logger } from "firebase-functions/v2";
import { HttpError } from "./errors";
import { sleep } from "./util";

// The key comes from process.env.COINGECKO_API_KEY (functions/.env written by CI). It never leaves the server.
const BASE = "https://pro-api.coingecko.com/api/v3";
const TIMEOUT_MS = 10_000;
const MAX_CACHE = 500;

type Query = Record<string, string | number | boolean | undefined>;

const cache = new Map<string, { exp: number; value: unknown }>();
const inflight = new Map<string, Promise<unknown>>();

// GET with an in-memory TTL cache and in-flight de-duplication, so many users asking about one token cost one upstream call.
export async function cg<T>(path: string, query: Query = {}, ttlMs = 60_000): Promise<T> {
  const url = new URL(BASE + path);
  for (const k of Object.keys(query).sort()) {
    const v = query[k];
    if (v !== undefined) url.searchParams.set(k, String(v));
  }
  const key = url.pathname + url.search;

  const hit = cache.get(key);
  if (hit && hit.exp > Date.now()) return hit.value as T;
  const pending = inflight.get(key);
  if (pending) return pending as Promise<T>;

  const p = request<T>(url)
    .then((v) => {
      if (cache.size >= MAX_CACHE) {
        const oldest = cache.keys().next().value;
        if (oldest !== undefined) cache.delete(oldest);
      }
      cache.set(key, { exp: Date.now() + ttlMs, value: v });
      return v;
    })
    .finally(() => inflight.delete(key));
  inflight.set(key, p);
  return p;
}

async function request<T>(url: URL): Promise<T> {
  const apiKey = process.env.COINGECKO_API_KEY;
  if (!apiKey) throw new HttpError(500, "server_misconfigured", "Server is not configured.");

  let last: unknown;
  for (let attempt = 0; attempt < 2; attempt++) {
    try {
      const res = await fetch(url, {
        headers: { accept: "application/json", "x-cg-pro-api-key": apiKey },
        signal: AbortSignal.timeout(TIMEOUT_MS),
      });
      if (res.ok) return (await res.json()) as T;
      if (res.status === 404) throw new HttpError(404, "not_found", "Not found.");
      if (res.status === 401 || res.status === 403) {
        logger.warn("coingecko refused", { path: url.pathname, status: res.status });
        throw new HttpError(502, "upstream_forbidden", "Data source refused the request.");
      }
      if (res.status === 429 || res.status >= 500) {
        logger.warn("coingecko busy", { path: url.pathname, status: res.status });
        last = new HttpError(503, "upstream_busy", "Data source is busy, try again.");
      } else {
        throw new HttpError(502, "upstream_error", "Data source error.");
      }
    } catch (e) {
      if (e instanceof HttpError) throw e;
      last = e;
    }
    if (attempt === 0) await sleep(400);
  }
  throw last instanceof HttpError ? last : new HttpError(503, "upstream_unreachable", "Data source is unreachable.");
}
