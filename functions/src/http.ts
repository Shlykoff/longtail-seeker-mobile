import { logger } from "firebase-functions/v2";
import { createAlert, assertAlertId, deleteAlert, listAlerts, registerDevice, StoredAlert } from "./alerts";
import { isAlertKind, ALERT_KINDS } from "./alerts-eval";
import { HttpError } from "./errors";
import { PagingError, parseLimit } from "./paging";
import { getPortfolio } from "./portfolio";
import { assertRwaId, listRwa, parseAssetType, parseDays, rwaDetail } from "./rwa";
import { analyzeToken, assertAddress, ATTRIBUTION, fetchInfo, fetchPrices, PriceRow, topHolders } from "./tokens";
import { db } from "./db";
import { swapExecute, swapOrder } from "./swap";
import { normalizeQuery } from "./search";
import { RateLimiter } from "./util";

export interface Req {
  method: string;
  url: string;
  headers: Record<string, string | string[] | undefined>;
  body: unknown;
  ip: string;
}
export interface Res {
  status: number;
  body: unknown;
}

const INSTALL_ID_RE = /^[0-9a-fA-F-]{36}$/;
const perInstall = new RateLimiter(60, 60_000);
const perIp = new RateLimiter(180, 60_000);

const ok = (body: unknown): Res => ({ status: 200, body });

function header(req: Req, name: string): string | undefined {
  const v = req.headers[name];
  return Array.isArray(v) ? v[0] : v;
}

function installId(req: Req): string | null {
  const v = header(req, "x-install-id");
  return v && INSTALL_ID_RE.test(v) ? v.toLowerCase() : null;
}

function requireInstall(req: Req): string {
  const id = installId(req);
  if (!id) throw new HttpError(400, "install_id_required", "Send a UUID in the x-install-id header.");
  return id;
}

function bodyObject(req: Req): Record<string, unknown> {
  if (typeof req.body !== "object" || req.body === null || Array.isArray(req.body)) {
    throw new HttpError(400, "bad_body", "Send a JSON object.");
  }
  return req.body as Record<string, unknown>;
}

// `now` is the live price and liquidity of an active alert's token, so the app needs one request for the Alerts tab, not two.
function alertDto(a: StoredAlert, now?: PriceRow) {
  return {
    id: a.id,
    token: a.token,
    symbol: a.symbol,
    name: a.name,
    kind: a.kind,
    threshold: a.threshold,
    createdAt: a.createdAt,
    firedAt: a.firedAt,
    firedValue: a.firedValue,
    swap: a.swap === true,
    now: a.firedAt === null && now ? { priceUsd: now.priceUsd, liquidityUsd: now.reserveUsd } : null,
  };
}

function checkThreshold(kind: string, v: unknown): number {
  if (typeof v !== "number" || !Number.isFinite(v) || v <= 0) throw new HttpError(400, "bad_threshold", "threshold must be a positive number.");
  if (kind === "top10_above" && v > 100) throw new HttpError(400, "bad_threshold", "threshold is a percentage, 1-100.");
  return v;
}

// Called by the scheduler every minute so an instance is always alive with its Firestore channel open.
// Touches Firestore at most once per 30 s, so an anonymous caller cannot turn this route into read load.
let lastWarmAt = 0;
async function warmup() {
  const now = Date.now();
  if (now - lastWarmAt > 30_000) {
    lastWarmAt = now;
    await db().doc("alerts/index").get().catch(() => undefined);
  }
  return { ok: true, time: now };
}

export async function handleRequest(req: Req): Promise<Res> {
  try {
    return await dispatch(req);
  } catch (e) {
    if (e instanceof HttpError || e instanceof PagingError) return { status: e.status, body: { error: { code: e.code, message: e.message } } };
    logger.error("unhandled error", { message: e instanceof Error ? e.message : String(e) });
    return { status: 500, body: { error: { code: "internal", message: "Something went wrong." } } };
  }
}

async function dispatch(req: Req): Promise<Res> {
  const url = new URL(req.url, "http://localhost");
  const m = url.pathname.match(/\/v1(\/.*)?$/);
  const seg = (m?.[1] ?? "").split("/").filter(Boolean).map((s) => decodeURIComponent(s));
  const [a, b, c] = seg;
  const method = req.method.toUpperCase();

  if (method === "GET" && a === "health" && !b) return ok({ ok: true, time: Date.now() });
  if (method === "GET" && a === "warmup" && !b) return ok(await warmup());

  const id = installId(req);
  if (!perIp.allow("ip:" + req.ip) || (id && !perInstall.allow(id))) {
    throw new HttpError(429, "rate_limited", "Too many requests, slow down.");
  }
  if (!m) throw new HttpError(404, "no_route", "Unknown route.");

  if (method === "GET") {
    if (a === "token" && b && !c) return ok(await analyzeToken(assertAddress(b)));

    if (a === "token" && b && c === "holders") {
      const limit = Math.min(40, Math.max(1, Number(url.searchParams.get("limit") ?? 10) || 10));
      return ok(await topHolders(assertAddress(b), limit));
    }

    if (a === "prices" && !b) {
      const list = (url.searchParams.get("addresses") ?? "").split(",").map((s) => s.trim()).filter(Boolean);
      if (list.length < 1 || list.length > 30) throw new HttpError(400, "bad_addresses", "Send 1-30 comma-separated addresses.");
      return ok({ prices: await fetchPrices(list.map(assertAddress)), attribution: ATTRIBUTION });
    }

    if (a === "portfolio" && b && !c) {
      const limit = parseLimit(url.searchParams.get("limit"), 50, 50);
      return ok(await getPortfolio(assertAddress(b), { limit, cursor: url.searchParams.get("cursor") }));
    }

    if (a === "rwa" && !b) {
      const type = parseAssetType(url.searchParams.get("type"));
      const limit = parseLimit(url.searchParams.get("limit"), 100, 100);
      return ok(await listRwa({ type, q: normalizeQuery(url.searchParams.get("q")), limit, cursor: url.searchParams.get("cursor") }));
    }
    if (a === "rwa" && b && !c) return ok(await rwaDetail(assertRwaId(b), parseDays(url.searchParams.get("days"))));

    if (a === "swap" && b === "order" && !c) return ok(await swapOrder(url.searchParams));

    if (a === "alerts" && !b) {
      const list = await listAlerts(requireInstall(req));
      const active = [...new Set(list.filter((x) => x.firedAt === null).map((x) => x.token))].slice(0, 30);
      const prices = active.length === 0 ? {} : await fetchPrices(active).catch(() => ({}) as Record<string, PriceRow>);
      return ok({ alerts: list.map((x) => alertDto(x, prices[x.token])), attribution: ATTRIBUTION });
    }
  }

  if (a === "device" && !b && method === "PUT") {
    const installId = requireInstall(req);
    const t = bodyObject(req).fcmToken;
    if (typeof t !== "string" || t.length < 20 || t.length > 4096) throw new HttpError(400, "bad_fcm_token", "fcmToken is required.");
    await registerDevice(installId, t);
    return ok({ ok: true });
  }

  if (a === "swap" && b === "execute" && !c && method === "POST") return ok(await swapExecute(bodyObject(req)));

  if (a === "alerts" && !b && method === "POST") {
    const installId = requireInstall(req);
    const body = bodyObject(req);
    const kind = body.kind;
    if (!isAlertKind(kind)) throw new HttpError(400, "bad_kind", `kind must be one of ${ALERT_KINDS.join(", ")}.`);
    const token = assertAddress(typeof body.token === "string" ? body.token : undefined);
    const threshold = checkThreshold(kind, body.threshold);
    if (body.swap !== undefined && typeof body.swap !== "boolean") throw new HttpError(400, "bad_swap", "swap must be true or false.");
    const swap = body.swap === true;
    const info = await fetchInfo(token); // also proves the token exists before we store anything
    const alert = await createAlert(installId, { token, symbol: info.symbol, name: info.name, kind, threshold, swap });
    return { status: 201, body: { alert: alertDto(alert) } };
  }

  if (a === "alerts" && b && !c && method === "DELETE") {
    await deleteAlert(requireInstall(req), assertAlertId(b));
    return ok({ ok: true });
  }

  throw new HttpError(404, "no_route", "Unknown route.");
}
