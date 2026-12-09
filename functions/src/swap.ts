import { logger } from "firebase-functions/v2";
import { HttpError } from "./errors";
import { assertAddress, ATTRIBUTION } from "./tokens";

// Buy sheet (screen 07). Thin proxy over Jupiter Swap API v2 (checked 2026-12-10):
//   GET  /order?inputMint&outputMint&amount[&taker]  without taker: quote only. With taker: also `transaction` (base64) + `requestId`.
//   POST /execute { signedTransaction (base64), requestId }  Jupiter lands the transaction.
// The app signs with the wallet (MWA); the server never sees a private key. Keyless quotes are limited to 0.5 req/s,
// so set JUPITER_API_KEY (free at developers.jup.ag) for anything beyond a demo.
const BASE = "https://api.jup.ag/swap/v2";
const TIMEOUT_MS = 15_000;

async function jup(path: string, init: RequestInit): Promise<unknown> {
  const headers: Record<string, string> = { accept: "application/json", ...(init.headers as Record<string, string> | undefined) };
  const key = process.env.JUPITER_API_KEY;
  if (key) headers["x-api-key"] = key;

  let res: Response;
  try {
    res = await fetch(BASE + path, { ...init, headers, signal: AbortSignal.timeout(TIMEOUT_MS) });
  } catch {
    throw new HttpError(503, "swap_unreachable", "Swap provider is unreachable.");
  }
  if (res.status === 429) throw new HttpError(503, "swap_busy", "Swap provider is busy, try again in a moment.");
  const text = await res.text();
  if (!res.ok) {
    logger.warn("jupiter error", { path: path.split("?")[0], status: res.status });
    // Jupiter's message is public (no route, bad mint, expired request); pass a trimmed copy so the app can show it.
    throw new HttpError(res.status >= 500 ? 502 : 422, "swap_rejected", text.slice(0, 300) || "Swap provider rejected the request.");
  }
  try {
    return JSON.parse(text);
  } catch {
    throw new HttpError(502, "swap_bad_response", "Swap provider sent an unreadable response.");
  }
}

export async function swapOrder(q: URLSearchParams) {
  const inputMint = assertAddress(q.get("inputMint"));
  const outputMint = assertAddress(q.get("outputMint"));
  const amount = q.get("amount") ?? "";
  if (!/^[1-9]\d{0,19}$/.test(amount)) throw new HttpError(400, "bad_amount", "amount must be a positive integer in base units.");
  const taker = q.get("taker");

  const params = new URLSearchParams({ inputMint, outputMint, amount });
  if (taker) params.set("taker", assertAddress(taker));
  const order = await jup(`/order?${params.toString()}`, { method: "GET" });
  return { order, attribution: ATTRIBUTION };
}

export async function swapExecute(body: Record<string, unknown>) {
  const { signedTransaction, requestId } = body;
  if (typeof signedTransaction !== "string" || !/^[A-Za-z0-9+/]+={0,2}$/.test(signedTransaction) || signedTransaction.length > 3000) {
    throw new HttpError(400, "bad_transaction", "signedTransaction must be a base64 string.");
  }
  if (typeof requestId !== "string" || !/^[\x21-\x7e]{1,200}$/.test(requestId)) {
    throw new HttpError(400, "bad_request_id", "requestId is required.");
  }
  const result = await jup("/execute", {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ signedTransaction, requestId }),
  });
  return { result };
}
