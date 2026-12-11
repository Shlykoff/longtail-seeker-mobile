import { logger } from "firebase-functions/v2";
import { loadAlerts, markFired, purgeAlerts, StoredAlert } from "./alerts";
import { describeAlert, evaluateAlert, needsHolderData } from "./alerts-eval";
import { sendPushes, PushItem } from "./push";
import { fetchInfo, fetchPrices, PriceRow } from "./tokens";
import { mapLimit } from "./util";

const KEEP_FIRED_MS = 7 * 24 * 3_600_000;
const HOLDER_CHECK_EVERY_MIN = 10; // holder shares move slowly; no need to spend a call per token per minute

// Runs once a minute (single Cloud Scheduler job). Reads one Firestore document, groups alerts by token,
// and makes at most one batched price call per 30 tokens plus (every 10 min) one info call per token with a holder alert.
export async function runAlertCheck(now = Date.now()): Promise<{ checked: number; fired: number }> {
  const all = await loadAlerts();

  const stale = all.filter((a) => a.firedAt !== null && now - a.firedAt > KEEP_FIRED_MS).map((a) => a.id);
  await purgeAlerts(stale).catch((e) => logger.warn("purge failed", { message: String(e) }));

  const active = all.filter((a) => a.firedAt === null);
  if (active.length === 0) return { checked: 0, fired: 0 };

  const checkHolders = new Date(now).getUTCMinutes() % HOLDER_CHECK_EVERY_MIN === 0;
  const toCheck = active.filter((a) => !needsHolderData(a.kind) || checkHolders);
  if (toCheck.length === 0) return { checked: 0, fired: 0 };

  const marketTokens = [...new Set(toCheck.filter((a) => !needsHolderData(a.kind)).map((a) => a.token))];
  const holderTokens = [...new Set(toCheck.filter((a) => needsHolderData(a.kind)).map((a) => a.token))];

  let prices: Record<string, PriceRow> = {};
  if (marketTokens.length > 0) prices = await fetchPrices(marketTokens, 20_000, 0).catch(() => ({}) as Record<string, PriceRow>);
  const infos = new Map<string, number | null>();
  await mapLimit(holderTokens, 4, async (t) => {
    infos.set(t, await fetchInfo(t, 5 * 60_000).then((i) => i.top10Pct).catch(() => null));
  });

  const hits: { alert: StoredAlert; value: number }[] = [];
  for (const alert of toCheck) {
    const p = prices[alert.token];
    const r = evaluateAlert(alert.kind, alert.threshold, {
      priceUsd: p?.priceUsd ?? null,
      liquidityUsd: p?.reserveUsd ?? null,
      top10Pct: infos.get(alert.token) ?? null,
    });
    if (r.fired && r.value !== null) hits.push({ alert, value: r.value });
  }

  // Mark first, then send: a missed push is better than the same push every minute.
  const firedIds = new Set(await markFired(hits.map((h) => ({ id: h.alert.id, value: h.value })), now));
  const pushes: PushItem[] = hits
    .filter((h) => firedIds.has(h.alert.id))
    .map(({ alert, value }) => {
      const msg = describeAlert(alert.kind, alert.symbol, alert.threshold, value);
      return {
        installId: alert.installId,
        title: msg.title,
        body: msg.body,
        data: { type: "alert", alertId: alert.id, token: alert.token, symbol: alert.symbol, kind: alert.kind, value: String(value), ...(alert.swap ? { swap: "1" } : {}) },
        dataOnly: alert.swap === true,
      };
    });
  await sendPushes(pushes).catch((e) => logger.error("send pushes failed", { message: String(e) }));

  logger.info("alert check", { checked: toCheck.length, fired: pushes.length });
  return { checked: toCheck.length, fired: pushes.length };
}
