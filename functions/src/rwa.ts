import { cg, cgMeta } from "./coingecko";
import { HttpError } from "./errors";
import { decodeCursor, nextCursor, upstreamPages } from "./paging";
import { search } from "./search";
import { num } from "./util";
import { ATTRIBUTION, biggestPool, fetchPools, NETWORK } from "./tokens";
import type { CgRwaChart, CgRwaDetail, CgRwaMarket, CgRwaMarketsResponse } from "./cg-types";

const ID_RE = /^[a-z0-9][a-z0-9._-]{0,63}$/i;
const TYPES = ["stock", "commodity", "etf"];
const DAYS = ["1", "7", "30", "90", "365"];
const MAX_POINTS = 200;

export function assertRwaId(id: string | undefined): string {
  if (!id || !ID_RE.test(id)) throw new HttpError(400, "bad_rwa_id", "Not a valid RWA id.");
  return id;
}

export function parseAssetType(v: string | null): string | undefined {
  if (!v) return undefined;
  if (!TYPES.includes(v)) throw new HttpError(400, "bad_asset_type", "type must be stock, commodity or etf.");
  return v;
}

export function parseDays(v: string | null): string {
  const d = v ?? "7";
  if (!DAYS.includes(d)) throw new HttpError(400, "bad_days", `days must be one of ${DAYS.join(", ")}.`);
  return d;
}

function items(r: CgRwaMarketsResponse): CgRwaMarket[] {
  return Array.isArray(r) ? r : (r.items ?? r.data ?? []);
}

function toRow(m: CgRwaMarket) {
  const t = m.tokenized_market_data ?? {};
  return {
    id: m.id ?? "",
    symbol: m.symbol ?? "",
    name: m.name ?? "",
    assetType: m.asset_type ?? null,
    imageUrl: m.image ?? null,
    priceUsd: num(t.current_price),
    change24hPct: num(t.price_change_percentage_24h),
    change7dPct: num(t.price_change_percentage_7d_in_currency),
    marketCapUsd: num(t.market_cap),
    volume24hUsd: num(t.total_volume),
    high24hUsd: num(t.high_24h),
    low24hUsd: num(t.low_24h),
  };
}

type RwaRow = ReturnType<typeof toRow>;

const MARKETS = { price_change_percentage: "24h,7d", order: "market_cap_desc" };
const BROWSE_PAGE = 100; // upstream page size; every client page is cut from these, so scrolling hits the cache
const INDEX_PAGE = 250; // the search index reads the whole list in the biggest pages Coingecko allows
const INDEX_MAX_PAGES = 10;
const INDEX_TTL_MS = 120_000;

// Every RWA that has a tokenized market (the same rows the browse list shows), best market cap first.
// ~1100 rows in 5 calls; cached, so a search costs nothing after the first one.
async function searchIndex(): Promise<RwaRow[]> {
  const page = (p: number) => cgMeta<CgRwaMarketsResponse>("/rwas/markets", { ...MARKETS, per_page: INDEX_PAGE, page: p }, INDEX_TTL_MS);
  const first = await page(1);
  const last =
    first.total !== null ? Math.min(INDEX_MAX_PAGES, Math.ceil(first.total / INDEX_PAGE)) : items(first.data).length >= INDEX_PAGE ? INDEX_MAX_PAGES : 1;
  const rest = await Promise.all(Array.from({ length: Math.max(0, last - 1) }, (_, i) => page(i + 2)));
  const byId = new Map<string, RwaRow>();
  for (const r of [first, ...rest]) {
    for (const m of items(r.data)) {
      const row = toRow(m);
      if (row.id !== "" && !byId.has(row.id)) byId.set(row.id, row);
    }
  }
  return [...byId.values()];
}

// Screen 13. Browse = market-cap order, cut from cached upstream pages. Search = ranked matches over the index.
// Both give the same shape: a page of rows, the number of rows behind it (null if unknown) and the cursor for the next page.
export async function listRwa(o: { type: string | undefined; q: string; limit: number; cursor: string | null }) {
  const scope = `${o.type ?? ""}|${o.q}`;
  const { offset } = decodeCursor(o.cursor, "rwa", scope);

  let rows: RwaRow[];
  let total: number | null;
  if (o.q !== "") {
    const hits = search((await searchIndex()).filter((r) => !o.type || r.assetType === o.type), o.q);
    rows = hits.slice(offset, offset + o.limit);
    total = hits.length;
  } else {
    const { pages, skip } = upstreamPages(offset, o.limit, BROWSE_PAGE);
    const got = await Promise.all(
      pages.map((p) => cgMeta<CgRwaMarketsResponse>("/rwas/markets", { ...MARKETS, per_page: BROWSE_PAGE, page: p, asset_type: o.type }, 60_000)),
    );
    rows = got.flatMap((g) => items(g.data)).slice(skip, skip + o.limit).map(toRow);
    total = got[0]?.total ?? null;
  }

  return {
    items: rows,
    total,
    nextCursor: nextCursor("rwa", scope, offset, rows.length, o.limit, total),
    attribution: ATTRIBUTION,
    fetchedAt: new Date().toISOString(),
  };
}

function downsample(points: [number, number][]): { t: number; price: number }[] {
  const step = Math.max(1, Math.ceil(points.length / MAX_POINTS));
  const out: { t: number; price: number }[] = [];
  for (let i = 0; i < points.length; i += step) out.push({ t: points[i][0], price: points[i][1] });
  const last = points[points.length - 1];
  if (last && out[out.length - 1]?.t !== last[0]) out.push({ t: last[0], price: last[1] });
  return out;
}

// Screen 14: stats, chart, and the Solana tokens that track this asset (with their own pool price and liquidity).
export async function rwaDetail(id: string, days: string) {
  const [meta, markets, chart] = await Promise.all([
    cg<CgRwaDetail>(`/rwas/${id}`, { tokens: true }, 120_000), // tokens are omitted unless asked for
    cg<CgRwaMarketsResponse>("/rwas/markets", { ids: id, price_change_percentage: "24h,7d" }, 60_000),
    cg<CgRwaChart>(`/rwas/${id}/market_chart`, { days }, 300_000).catch(() => null),
  ]);
  const market = items(markets).find((m) => m.id === id) ?? items(markets)[0];
  if (!market && !meta.id) throw new HttpError(404, "rwa_not_found", "RWA not found.");
  const row = market ? toRow(market) : null;

  const solana = (meta.tokens ?? []).filter((t) => typeof t.platforms?.[NETWORK] === "string" && t.platforms[NETWORK] !== "").slice(0, 3);
  const onSolana = await Promise.all(
    solana.map(async (t) => {
      const address = t.platforms![NETWORK];
      const pool = await fetchPools(address).then(biggestPool).catch(() => null);
      const poolPrice = pool?.priceUsd ?? null;
      const ref = row?.priceUsd ?? null;
      return {
        address,
        symbol: t.symbol ?? "",
        name: t.name ?? "",
        issuer: t.issuer_details?.name ?? null,
        priceUsd: poolPrice,
        liquidityUsd: pool?.reserveUsd ?? null,
        // Pool price vs the aggregated tokenized price across all chains: >0 premium, <0 discount.
        premiumPct: poolPrice !== null && ref !== null && ref > 0 ? (poolPrice / ref - 1) * 100 : null,
      };
    }),
  );

  return {
    ...(row ?? { id, symbol: meta.symbol ?? "", name: meta.name ?? "", assetType: meta.asset_type ?? null }),
    chart: { days, points: downsample(chart?.tokenized_prices ?? []) },
    onSolana,
    attribution: ATTRIBUTION,
    fetchedAt: new Date().toISOString(),
  };
}
