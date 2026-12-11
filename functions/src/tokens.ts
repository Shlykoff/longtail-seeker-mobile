import { cg } from "./coingecko";
import { HttpError } from "./errors";
import { num, str, chunk } from "./util";
import { raceTimeout } from "./resilient";
import { computeVerdict, Verdict } from "./verdict";
import type { CgInfoResponse, CgPoolsResponse, CgPriceResponse, CgTopHoldersResponse } from "./cg-types";

export const NETWORK = "solana";
export const ATTRIBUTION = "Data by Coingecko API";

const ESTABLISHED_MIN_LIQUIDITY_USD = 1_000_000;
const TOP_HOLDERS_BUDGET_MS = 4_000;
const ADDRESS_RE = /^[1-9A-HJ-NP-Za-km-z]{32,44}$/;

export function assertAddress(a: string | undefined | null): string {
  if (!a || !ADDRESS_RE.test(a)) throw new HttpError(400, "bad_address", "Not a valid Solana address.");
  return a;
}

export interface TokenInfo {
  address: string;
  name: string;
  symbol: string;
  imageUrl: string | null;
  verified: boolean;
  coingeckoCoinId: string | null;
  gtScore: number | null;
  isNsfw: boolean;
  mintAuthority: string | null;
  freezeAuthority: string | null;
  isHoneypot: boolean | string | null;
  holdersCount: number | null;
  distribution: Record<string, number>;
  top10Pct: number | null;
  devHoldingPct: number | null;
  launchpad: { graduationPct: number | null; completed: boolean } | null;
}

export async function fetchInfo(address: string, ttlMs = 60_000): Promise<TokenInfo> {
  const r = await cg<CgInfoResponse>(`/onchain/networks/${NETWORK}/tokens/${address}/info`, {}, ttlMs);
  const a = r.data?.attributes;
  if (!a) throw new HttpError(404, "token_not_found", "Token not found.");
  const distribution: Record<string, number> = {};
  for (const [k, v] of Object.entries(a.holders?.distribution_percentage ?? {})) {
    const n = num(v);
    if (n !== null) distribution[k] = n;
  }
  return {
    address,
    name: a.name ?? "Unknown token",
    symbol: a.symbol ?? "?",
    imageUrl: a.image?.large ?? a.image_url ?? null,
    verified: a.gt_verified === true,
    coingeckoCoinId: a.coingecko_coin_id ?? null,
    gtScore: num(a.gt_score),
    isNsfw: a.is_nsfw === true,
    mintAuthority: a.mint_authority ?? null,
    freezeAuthority: a.freeze_authority ?? null,
    isHoneypot: a.is_honeypot ?? null,
    holdersCount: num(a.holders?.count),
    distribution,
    top10Pct: distribution["top_10"] ?? null,
    devHoldingPct: num(a.developer_holding_percentage),
    launchpad: a.launchpad_details
      ? { graduationPct: num(a.launchpad_details.graduation_percentage), completed: a.launchpad_details.completed === true }
      : null,
  };
}

export interface PoolSummary {
  address: string;
  name: string;
  reserveUsd: number | null;
  priceUsd: number | null;
  change24hPct: number | null;
  volume24hUsd: number | null;
  createdAt: string | null;
  tx: Record<string, { buys?: number; sells?: number }>;
}

export async function fetchPools(address: string, ttlMs = 30_000): Promise<PoolSummary[]> {
  const r = await cg<CgPoolsResponse>(`/onchain/networks/${NETWORK}/tokens/${address}/pools`, {}, ttlMs);
  return (r.data ?? []).map((p) => {
    const a = p.attributes ?? {};
    return {
      address: a.address ?? "",
      name: a.name ?? "",
      reserveUsd: num(a.reserve_in_usd),
      priceUsd: num(a.token_price_usd),
      change24hPct: num(a.price_change_percentage?.h24),
      volume24hUsd: num(a.volume_usd?.h24),
      createdAt: str(a.pool_created_at),
      tx: a.transactions ?? {},
    };
  });
}

export function biggestPool(pools: PoolSummary[]): PoolSummary | null {
  let best: PoolSummary | null = null;
  for (const p of pools) if (!best || (p.reserveUsd ?? -1) > (best.reserveUsd ?? -1)) best = p;
  return best;
}

// Smallest recent window that has a meaningful sample (>= 10 trades).
function recentTrades(pool: PoolSummary): { buys: number; sells: number; window: string } | null {
  for (const w of ["h1", "h6", "h24"]) {
    const t = pool.tx[w];
    const buys = t?.buys ?? 0;
    const sells = t?.sells ?? 0;
    if (buys + sells >= 10) return { buys, sells, window: w };
  }
  return null;
}

export interface PriceRow {
  priceUsd: number | null;
  change24hPct: number | null;
  reserveUsd: number | null;
}

// Cheap batched price + liquidity (<= 30 addresses per upstream call). Used by /prices and the alert checker.
// The alert checker passes staleMs = 0: an alert must never be judged on an old price.
export async function fetchPrices(addresses: string[], ttlMs = 30_000, staleMs?: number): Promise<Record<string, PriceRow>> {
  const out: Record<string, PriceRow> = {};
  const parts = await Promise.all(
    chunk([...new Set(addresses)], 30).map((part) =>
      cg<CgPriceResponse>(
        `/onchain/simple/networks/${NETWORK}/token_price/${part.join(",")}`,
        { include_24hr_price_change: true, include_total_reserve_in_usd: true, include_inactive_source: true },
        ttlMs,
        staleMs,
      ).then((r) => ({ part, a: r.data?.attributes })),
    ),
  );
  for (const { part, a } of parts) {
    for (const addr of part) {
      out[addr] = {
        priceUsd: num(a?.token_prices?.[addr]),
        change24hPct: num(a?.h24_price_change_percentage?.[addr]),
        reserveUsd: num(a?.total_reserve_in_usd?.[addr]),
      };
    }
  }
  return out;
}

export interface TokenAnalysis {
  address: string;
  name: string;
  symbol: string;
  imageUrl: string | null;
  verified: boolean;
  established: boolean;
  gtScore: number | null;
  isNsfw: boolean;
  market: {
    priceUsd: number | null;
    change24hPct: number | null;
    liquidityUsd: number | null;
    volume24hUsd: number | null;
    poolAddress: string | null;
    poolName: string | null;
    sellPressureWindow: string | null;
  };
  holders: {
    count: number | null;
    top10Pct: number | null;
    devPct: number | null;
    distribution: Record<string, number>;
  };
  launchpad: TokenInfo["launchpad"];
  verdict: Verdict;
  attribution: string;
  fetchedAt: string;
}

// Scan screen + Verdict: token info and pools, scored by Tail's own rules.
export async function analyzeToken(address: string): Promise<TokenAnalysis> {
  const [infoR, poolsR] = await Promise.allSettled([fetchInfo(address), fetchPools(address)]);
  const pools = poolsR.status === "fulfilled" ? poolsR.value : [];
  // No token info and no pools: unknown token (or upstream down). Don't invent a verdict.
  if (infoR.status === "rejected" && pools.length === 0) throw infoR.reason;
  const info = infoR.status === "fulfilled" ? infoR.value : null;

  const pool = biggestPool(pools);
  const trades = pool ? recentTrades(pool) : null;
  // Token age = oldest pool we can see; a fresh pool next to an old one doesn't make the token new.
  const oldest = pools
    .map((p) => p.createdAt)
    .filter((d): d is string => d !== null)
    .sort()[0] ?? null;

  // Established = reviewed by Coingecko (has a coin id), GT-verified, and at least $1M of liquidity across pools.
  const totalReserveUsd = pools.reduce((sum, p) => sum + (p.reserveUsd ?? 0), 0);
  const established = !!info && info.verified && info.coingeckoCoinId !== null && totalReserveUsd >= ESTABLISHED_MIN_LIQUIDITY_USD;

  const verdict = computeVerdict({
    established,
    mintAuthority: info?.mintAuthority,
    freezeAuthority: info?.freezeAuthority,
    isHoneypot: info?.isHoneypot,
    liquidityUsd: pool?.reserveUsd ?? null,
    poolCreatedAt: oldest,
    top10Pct: info?.top10Pct ?? null,
    devHoldingPct: info?.devHoldingPct ?? null,
    buys: trades?.buys ?? null,
    sells: trades?.sells ?? null,
  });

  return {
    address,
    name: info?.name ?? pool?.name ?? "Unknown token",
    symbol: info?.symbol ?? "?",
    imageUrl: info?.imageUrl ?? null,
    verified: info?.verified ?? false,
    established,
    gtScore: info?.gtScore ?? null,
    isNsfw: info?.isNsfw ?? false,
    market: {
      priceUsd: pool?.priceUsd ?? null,
      change24hPct: pool?.change24hPct ?? null,
      liquidityUsd: pool?.reserveUsd ?? null,
      volume24hUsd: pool?.volume24hUsd ?? null,
      poolAddress: pool?.address || null,
      poolName: pool?.name || null,
      sellPressureWindow: trades?.window ?? null,
    },
    holders: {
      count: info?.holdersCount ?? null,
      top10Pct: info?.top10Pct ?? null,
      devPct: info?.devHoldingPct ?? null,
      distribution: info?.distribution ?? {},
    },
    launchpad: info?.launchpad ?? null,
    verdict,
    attribution: ATTRIBUTION,
    fetchedAt: new Date().toISOString(),
  };
}

export interface HolderRow {
  rank: number;
  address: string;
  label: string | null;
  amount: number | null;
  percentage: number | null;
  valueUsd: number | null;
  explorerUrl: string | null;
}

// Screen 06. Wallet list is Analyst+ (beta); without it we fall back to the Basic distribution from /info.
export async function topHolders(address: string, limit: number) {
  // The fallback is started right away (it is usually already cached by the /token call), so a slow beta endpoint
  // costs at most TOP_HOLDERS_BUDGET_MS instead of its whole retry budget. The slow call keeps running and fills the cache.
  const fallback = fetchInfo(address, 120_000);
  fallback.catch(() => undefined);
  try {
    const r = await raceTimeout(
      cg<CgTopHoldersResponse>(`/onchain/networks/${NETWORK}/tokens/${address}/top_holders`, { holders: limit }, 120_000),
      TOP_HOLDERS_BUDGET_MS,
    );
    const rows: HolderRow[] = (r?.data?.attributes?.holders ?? []).map((h, i) => ({
      rank: h.rank ?? i + 1,
      address: h.address ?? "",
      label: h.label ?? null,
      amount: num(h.amount),
      percentage: num(h.percentage),
      valueUsd: num(h.value),
      explorerUrl: h.explorer_url ?? null,
    }));
    if (rows.length > 0) {
      return { source: "top_holders" as const, holders: rows, distribution: null, count: null, attribution: ATTRIBUTION };
    }
  } catch (e) {
    if (e instanceof HttpError && e.status === 404) throw e;
  }
  const info = await fallback;
  return {
    source: "distribution" as const,
    holders: [] as HolderRow[],
    distribution: info.distribution,
    count: info.holdersCount,
    attribution: ATTRIBUTION,
  };
}
