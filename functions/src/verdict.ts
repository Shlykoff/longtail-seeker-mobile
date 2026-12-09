// Tail's own deterministic risk score (not Coingecko's). Pure: no I/O, no imports.
// Rules mirror the "Verdict rules" table on the Figma "Data map" page.
// Start at 100 and subtract. Safe >= 70, Caution 40-69, High risk < 40.
// Unknown data is never a pass: it costs nothing but is shown as "unknown" and caps the level.

export type Level = "safe" | "caution" | "high_risk";
export type CheckStatus = "pass" | "warn" | "fail" | "unknown";
export type CheckId =
  | "mint_authority"
  | "freeze_authority"
  | "honeypot"
  | "liquidity"
  | "pool_age"
  | "top10_holders"
  | "developer_holding"
  | "sell_pressure";

export interface VerdictInput {
  mintAuthority: string | null | undefined;
  freezeAuthority: string | null | undefined;
  isHoneypot: boolean | string | null | undefined;
  liquidityUsd: number | null;
  poolCreatedAt: string | null;
  top10Pct: number | null;
  devHoldingPct: number | null;
  buys: number | null;
  sells: number | null;
  // CoinGecko-listed, GT-verified and deep (>= $1M across pools). Concentration and issuer-held authorities are normal there.
  established?: boolean;
  nowMs?: number;
}

export interface Check {
  id: CheckId;
  label: string;
  status: CheckStatus;
  penalty: number;
  detail: string;
  flag: string;
}

export interface Verdict {
  score: number;
  level: Level;
  headline: string;
  checks: Check[];
  unknownCount: number;
}

const HOUR = 3_600_000;
const MIN_TRADES = 10;
const FALSEY = new Set(["no", "none", "false", "revoked", "0"]);

function parseAuthority(v: string | null | undefined): "active" | "revoked" | "unknown" {
  if (v === null || v === undefined) return "unknown";
  const s = String(v).trim().toLowerCase();
  if (s === "" || s === "unknown" || s === "null") return "unknown";
  return FALSEY.has(s) ? "revoked" : "active";
}

function parseHoneypot(v: boolean | string | null | undefined): boolean | null {
  if (v === true || v === "true" || v === "yes") return true;
  if (v === false || v === "false" || v === "no") return false;
  return null;
}

function check(
  id: CheckId,
  label: string,
  status: CheckStatus,
  penalty: number,
  detail: string,
  flag: string,
): Check {
  return { id, label, status, penalty, detail, flag };
}

function authorityCheck(
  id: CheckId,
  label: string,
  raw: string | null | undefined,
  penalty: number,
  what: string,
  established: boolean,
): Check {
  const s = parseAuthority(raw);
  const lower = label.toLowerCase();
  if (s === "active" && established) {
    return check(id, label, "warn", 10, `${label} is active, held by the issuer or protocol. Normal for an established token, but it can be used.`, `${lower} is active (issuer-controlled)`);
  }
  if (s === "active") return check(id, label, "fail", penalty, `${label} is still active: ${what}`, `${lower} is active`);
  if (s === "revoked") return check(id, label, "pass", 0, `${label} is revoked.`, "");
  return check(id, label, "unknown", 0, `${label} could not be checked.`, `${lower} unknown`);
}

// First matching tier wins. tiers: [threshold, penalty], most severe first.
function tiered(
  id: CheckId,
  label: string,
  value: number | null,
  below: boolean,
  tiers: [number, number][],
  unit: (n: number) => string,
  describe: (v: string, bad: boolean) => string,
  flag: (v: string) => string,
): Check {
  if (value === null || !Number.isFinite(value)) {
    return check(id, label, "unknown", 0, `${label} is unknown.`, `${label.toLowerCase()} unknown`);
  }
  const v = unit(value);
  for (let i = 0; i < tiers.length; i++) {
    const [t, p] = tiers[i];
    if (below ? value < t : value > t) {
      return check(id, label, i === 0 ? "fail" : "warn", p, describe(v, true), flag(v));
    }
  }
  return check(id, label, "pass", 0, describe(v, false), "");
}

const usd = (n: number) =>
  n >= 1e9 ? `$${Math.round(n / 1e7) / 100}B` : n >= 1e6 ? `$${Math.round(n / 1e4) / 100}M` : n >= 1000 ? `$${Math.round(n / 1000)}K` : `$${Math.round(n)}`;
const pct = (n: number) => `${Math.round(n * 10) / 10}%`;
const age = (hours: number) => (hours < 48 ? `${Math.max(1, Math.round(hours))}h` : `${Math.round(hours / 24)}d`);

export function computeVerdict(input: VerdictInput): Verdict {
  const now = input.nowMs ?? Date.now();
  const checks: Check[] = [];

  const est = input.established === true;
  checks.push(authorityCheck("mint_authority", "Mint authority", input.mintAuthority, 30, "the creator can print more tokens.", est));
  checks.push(authorityCheck("freeze_authority", "Freeze authority", input.freezeAuthority, 25, "the creator can freeze your tokens.", est));

  const hp = parseHoneypot(input.isHoneypot);
  checks.push(
    hp === true
      ? check("honeypot", "Honeypot", "fail", 50, "Flagged as a honeypot: you may not be able to sell.", "flagged as a honeypot")
      : hp === false
        ? check("honeypot", "Honeypot", "pass", 0, "Not flagged as a honeypot.", "")
        : check("honeypot", "Honeypot", "unknown", 0, "Honeypot status could not be checked.", "honeypot status unknown"),
  );

  checks.push(
    tiered("liquidity", "Liquidity", input.liquidityUsd, true, [[10_000, 25], [50_000, 12]], usd,
      (v, bad) => (bad ? `Only ${v} in the biggest pool: easy to move and hard to exit.` : `${v} in the biggest pool.`),
      (v) => `thin liquidity (${v})`),
  );

  const created = input.poolCreatedAt ? Date.parse(input.poolCreatedAt) : NaN;
  const ageHours = Number.isFinite(created) ? Math.max(0, (now - created) / HOUR) : null;
  checks.push(
    tiered("pool_age", "Pool age", ageHours, true, [[24, 15], [24 * 7, 8]], age,
      (v, bad) => (bad ? `Trading for only ${v}: too new to have a track record.` : `Trading for ${v}.`),
      (v) => `very new (${v} old)`),
  );

  const top10 = tiered("top10_holders", "Top 10 holders", input.top10Pct, false, [[60, 25], [30, 8]], pct,
    (v) => `The 10 biggest wallets hold ${v} of the supply.`,
    (v) => `top 10 wallets hold ${v}`);
  // Coingecko counts exchanges, pools and treasuries as holders, so for an established token a high share is not a warning.
  checks.push(
    est && (top10.status === "fail" || top10.status === "warn")
      ? check("top10_holders", "Top 10 holders", "pass", 0, `${top10.detail} Normal for an established token: exchanges, pools and treasuries count as holders.`, "")
      : top10,
  );

  checks.push(
    tiered("developer_holding", "Developer holding", input.devHoldingPct, false, [[20, 15], [10, 6]], pct,
      (v) => `The developer holds ${v} of the supply.`,
      (v) => `developer holds ${v}`),
  );

  const total = input.buys !== null && input.sells !== null ? input.buys + input.sells : null;
  if (total === null || total < MIN_TRADES) {
    checks.push(check("sell_pressure", "Sell pressure", "unknown", 0, "Too few recent trades to judge sell pressure.", "sell pressure unknown"));
  } else {
    const share = ((input.sells as number) / total) * 100;
    checks.push(
      share > 65
        ? check("sell_pressure", "Sell pressure", "warn", 10, `${pct(share)} of recent trades are sells.`, `heavy selling (${pct(share)} sells)`)
        : check("sell_pressure", "Sell pressure", "pass", 0, `${pct(share)} of recent trades are sells.`, ""),
    );
  }

  const penalty = checks.reduce((sum, c) => sum + c.penalty, 0);
  let score = Math.max(0, 100 - penalty);
  const unknownCount = checks.filter((c) => c.status === "unknown").length;
  // Honeypot is "unknown" for most Solana tokens (even BONK, USDC), so it is shown but does not cap the level on its own.
  const criticalUnknown = checks.some((c) => (c.id === "mint_authority" || c.id === "freeze_authority") && c.status === "unknown");
  const fails = checks.filter((c) => c.status === "fail").length;

  let level: Level = score >= 70 ? "safe" : score >= 40 ? "caution" : "high_risk";
  // The sum alone is too forgiving: "new + thin" or "mint authority active" still added up to Safe.
  // So severity gates apply on top of it: a honeypot or two serious failures is High risk, one serious failure is never Safe.
  if (hp === true || fails >= 2) level = "high_risk";
  else if (fails === 1 && level === "safe") level = "caution";
  // Safe means you can get out: liquidity under $50K (or unknown) is never Safe, whatever else adds up.
  if (level === "safe" && checks.find((c) => c.id === "liquidity")?.status !== "pass") level = "caution";
  // Unknown is never a pass: missing mint/freeze data (or too much missing data overall) can't read as "safe".
  if (level === "safe" && (criticalUnknown || unknownCount >= 3)) level = "caution";
  // Keep the number consistent with the label.
  score = Math.min(score, level === "high_risk" ? 39 : level === "caution" ? 69 : 100);

  const flags = checks
    .filter((c) => c.flag !== "")
    .sort((a, b) => b.penalty - a.penalty)
    .map((c) => c.flag);

  return { score, level, headline: headline(level, flags, unknownCount), checks, unknownCount };
}

function headline(level: Level, flags: string[], unknownCount: number): string {
  const top = flags.slice(0, 3).join(", ");
  if (level === "high_risk") return `High risk: ${top}.`;
  if (level === "caution") return top ? `Be careful: ${top}.` : "Not enough data to call this safe.";
  if (top) return `Looks fine, but note: ${top}.`;
  return unknownCount > 0 ? "No red flags found, but some data is unknown." : "No red flags found.";
}
