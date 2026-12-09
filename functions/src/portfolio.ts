import { cg } from "./coingecko";
import { num, mapLimit } from "./util";
import { analyzeToken, ATTRIBUTION, NETWORK } from "./tokens";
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
  pnl: { realizedUsd: number | null; unrealizedUsd: number | null } | null;
  risk: { level: Level; score: number; headline: string } | null;
}

const RISK_CHECKED = 8; // verdicts cost 2 upstream calls per token, so only the biggest holdings get one

// Screen 11. Balances are Analyst+. PnL is best-effort: the docs don't confirm Solana, so any failure yields pnl: null.
export async function getPortfolio(wallet: string) {
  const balances = await cg<CgBalancesResponse>(
    `/onchain/wallets/${wallet}/balances`,
    { networks: NETWORK, sort: "value_usd_desc", per_page: 50, value_usd_min: 0.01 },
    60_000,
  );
  const b = balances.data?.attributes;

  const pnlR = await cg<CgPnlResponse>(`/onchain/wallets/${wallet}/pnl`, { networks: NETWORK, per_page: 100 }, 60_000).catch(() => null);
  const pnlA = pnlR?.data?.attributes;
  const pnlByToken = new Map<string, { realizedUsd: number | null; unrealizedUsd: number | null }>();
  for (const t of pnlA?.token_stats ?? []) {
    if (t.address) pnlByToken.set(t.address, { realizedUsd: num(t.realized_pnl_usd), unrealizedUsd: num(t.unrealized_pnl_usd) });
  }

  const holdings: Holding[] = (b?.balances ?? []).map((x) => {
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
      pnl: pnlByToken.get(address) ?? null,
      risk: null,
    };
  });

  const toCheck = holdings.filter((h) => !h.isNative && h.address !== "").slice(0, RISK_CHECKED);
  await mapLimit(toCheck, 4, async (h) => {
    try {
      const a = await analyzeToken(h.address);
      h.risk = { level: a.verdict.level, score: a.verdict.score, headline: a.verdict.headline };
    } catch {
      h.risk = null; // unknown stays unknown in the UI; never a pass
    }
  });

  return {
    wallet,
    totalValueUsd: num(b?.total_value_usd),
    holdings,
    redFlagCount: holdings.filter((h) => h.risk && h.risk.level !== "safe").length,
    pnl: pnlA
      ? { realizedUsd: num(pnlA.total_realized_pnl_usd), unrealizedUsd: num(pnlA.total_unrealized_pnl_usd) }
      : null,
    attribution: ATTRIBUTION,
    fetchedAt: new Date().toISOString(),
  };
}
