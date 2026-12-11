// Name search over the RWA list, no imports so tests can load it.

export interface Searchable {
  id: string;
  symbol: string;
  name: string;
}

const MAX_QUERY = 40;

// Lower-case, collapse spaces, cap the length. Empty means "no search".
export function normalizeQuery(v: string | null): string {
  return (v ?? "").toLowerCase().replace(/\s+/g, " ").trim().slice(0, MAX_QUERY);
}

// 0 exact ticker, 1 ticker prefix, 2 name (or a word of it) starts with the query, 3 contained anywhere, -1 no match.
export function rank(row: Searchable, q: string): number {
  const sym = row.symbol.toLowerCase();
  const name = row.name.toLowerCase();
  if (sym === q) return 0;
  if (sym.startsWith(q)) return 1;
  if (name.startsWith(q) || name.split(/[\s.\-_,&()]+/).some((w) => w.startsWith(q))) return 2;
  if (name.includes(q) || sym.includes(q) || row.id.toLowerCase().includes(q)) return 3;
  return -1;
}

// Matches best first. Rows of equal rank keep the order they came in (the list is sorted by market cap, so bigger first).
export function search<T extends Searchable>(rows: T[], q: string): T[] {
  const scored: { row: T; r: number }[] = [];
  for (const row of rows) {
    const r = rank(row, q);
    if (r >= 0) scored.push({ row, r });
  }
  scored.sort((a, b) => a.r - b.r); // Array.prototype.sort is stable
  return scored.map((s) => s.row);
}
