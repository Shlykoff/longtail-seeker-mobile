import { cg, cgMeta } from "./coingecko";
import { decodeCursor, nextCursor, upstreamPages } from "./paging";
import { num, mapLimit } from "./util";
import { analyzeToken, ATTRIBUTION, fetchPrices, NETWORK } from "./tokens";
import type { PriceRow } from "./tokens";
import { raceTimeout } from "./resilient";
import type { Level } from "./verdict";
import type { CgBalancesResponse, CgPnlResponse } from "./cg-types";

export interface Holding {
  address: string;
  symbol: string;
  name: string;
  isNative: boolean;
  balance: number | null;
  priceUsd: number | null;
  valueUsd: number | null;
  change24hPct: number | null;
  pnl: { realizedUsd: number | null; unrealizedUsd: number | null } | null;
  risk: { level: Level; score: number; headline: string } | null;
}

const RISK_CHECKED = 8; // verdicts cost 2 upstream calls per token, so only the first rows of each page get one
const RISK_BUDGET_MS = 5_000; // slower verdicts are left as unknown (never a pass) and keep warming the cache for the next load
const BALANCE_PAGE = 100; // upstream page size; every client page is cut from these, so scrolling hits the cache
const PNL_ROWS = 300; // the most PnL rows Coingecko returns in one call; one cached call serves every page

// Screen 11. One page of holdings (biggest first) plus whole-wallet figures. Balances are Analyst+.
// PnL is best-effort: the docs don't confirm Solana, so any failure yields pnl: null.
export async function getPortfolio(wallet: string, o: { limit: number; cursor: string | null }) {
  const { offset } = decodeCursor(o.cursor, "portfolio", wallet);
  const { pages, skip } = upstreamPages(offset, o.limit, BALANCE_PAGE);

  // Balances and PnL are independent: ask for both at once.
  const [got, pnlR] = await Promise.all([
    Promise.all(
      pages.map((p) =>
        cgMeta<CgBalancesResponse>(
          `/onchain/wallets/${wallet}/balances`,
          { networks: NETWORK, sort: "value_usd_desc", per_page: BALANCE_PAGE, page: p, value_usd_min: 0.01 },
          60_000,
        ),
      ),
    ),
    cg<CgPnlResponse>(`/onchain/wallets/${wallet}/pnl`, { networks: NETWORK, per_page: PNL_ROWS }, 60_000).catch(() => null),
  ]);
  const b = got[0].data.data?.attributes;
  const rows = got.flatMap((g) => g.data.data?.attributes?.balances ?? []).slice(skip, skip + o.limit);
  const total = num(b?.total_holdings);
  const pnlA = pnlR?.data?.attributes;
  const pnlByToken = new Map<string, { realizedUsd: number | null; unrealizedUsd: number | null }>();
  for (const t of pnlA?.token_stats ?? []) {
    if (t.address) pnlByToken.set(t.address, { realizedUsd: num(t.realized_pnl_usd), unrealizedUsd: num(t.unrealized_pnl_usd) });
  }

  const holdings: Holding[] = rows.map((x) => {
    const decimals = x.decimals ?? 0;
    const raw = num(x.balance_raw);
    const address = x.address ?? "";
    return {
      address,
      symbol: x.symbol ?? "?",
      name: x.name ?? "Unknown token",
      isNative: x.token_type === "native",
      balance: num(x.balance) ?? (raw !== null ? raw / 10 ** decimals : null),
      priceUsd: num(x.price_usd),
      valueUsd: num(x.value_usd),
      change24hPct: null,
      pnl: pnlByToken.get(address) ?? null,
      risk: null,
    };
  });

  // 24h change and the risk verdicts run side by side; the app no longer needs a second round trip for the change.
  const priced = [...new Set(holdings.map((h) => h.address).filter((a) => a !== ""))];
  const pricesP: Promise<Record<string, PriceRow>> =
    priced.length === 0 ? Promise.resolve({}) : fetchPrices(priced).catch(() => ({}) as Record<string, PriceRow>);

  const toCheck = holdings.filter((h) => !h.isNative && h.address !== "").slice(0, RISK_CHECKED);
  const riskP = mapLimit(toCheck, RISK_CHECKED, async (h) => {
    try {
      const a = await analyzeToken(h.address);
      h.risk = { level: a.verdict.level, score: a.verdict.score, headline: a.verdict.headline };
    } catch {
      h.risk = null; // unknown stays unknown in the UI; never a pass
    }
  });

  const prices = await pricesP;
  for (const h of holdings) h.change24hPct = prices[h.address]?.change24hPct ?? null;
  await raceTimeout(riskP, RISK_BUDGET_MS);

  return {
    wallet,
    totalValueUsd: num(b?.total_value_usd),
    holdings,
    total,
    nextCursor: nextCursor("portfolio", wallet, offset, holdings.length, o.limit, total),
    redFlagCount: holdings.filter((h) => h.risk && h.risk.level !== "safe").length,
    pnl: pnlA
      ? { realizedUsd: num(pnlA.total_realized_pnl_usd), unrealizedUsd: num(pnlA.total_unrealized_pnl_usd) }
      : null,
    attribution: ATTRIBUTION,
    fetchedAt: new Date().toISOString(),
  };
}
