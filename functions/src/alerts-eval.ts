// Pure alert logic: when does an alert fire, and what does the push say. No I/O, no imports.

export const ALERT_KINDS = ["price_above", "price_below", "liquidity_below", "top10_above"] as const;
export type AlertKind = (typeof ALERT_KINDS)[number];

export interface Snapshot {
  priceUsd: number | null;
  liquidityUsd: number | null;
  top10Pct: number | null;
}

export function isAlertKind(v: unknown): v is AlertKind {
  return typeof v === "string" && (ALERT_KINDS as readonly string[]).includes(v);
}

// Holder share needs a heavier call (token info); price and liquidity share one batched call.
export function needsHolderData(kind: AlertKind): boolean {
  return kind === "top10_above";
}

// Unknown value never fires.
export function evaluateAlert(kind: AlertKind, threshold: number, snap: Snapshot): { fired: boolean; value: number | null } {
  const value =
    kind === "price_above" || kind === "price_below"
      ? snap.priceUsd
      : kind === "liquidity_below"
        ? snap.liquidityUsd
        : snap.top10Pct;
  if (value === null || !Number.isFinite(value)) return { fired: false, value: null };
  const fired =
    kind === "price_above" ? value >= threshold :
    kind === "top10_above" ? value >= threshold :
    value <= threshold; // price_below, liquidity_below
  return { fired, value };
}

export function fmtUsd(n: number): string {
  if (n <= 0) return "$0";
  if (n >= 1000) return "$" + Math.round(n).toLocaleString("en-US");
  if (n >= 1) return "$" + n.toFixed(2);
  const digits = Math.min(12, 2 - Math.floor(Math.log10(n)));
  return "$" + n.toFixed(digits).replace(/0+$/, "");
}

export function describeAlert(kind: AlertKind, symbol: string, threshold: number, value: number): { title: string; body: string } {
  switch (kind) {
    case "price_above":
      return { title: `${symbol} is above ${fmtUsd(threshold)}`, body: `Now ${fmtUsd(value)}. Open Tail to check the verdict before you act.` };
    case "price_below":
      return { title: `${symbol} fell below ${fmtUsd(threshold)}`, body: `Now ${fmtUsd(value)}. Open Tail to check what changed.` };
    case "liquidity_below":
      return { title: `${symbol} liquidity dropped`, body: `${fmtUsd(value)} left, under your ${fmtUsd(threshold)} limit. Exiting may get harder.` };
    case "top10_above":
      return { title: `${symbol} is getting concentrated`, body: `Top 10 wallets now hold ${Math.round(value * 10) / 10}% (limit ${threshold}%).` };
  }
}
