// Upstream-resilience helpers. No imports on purpose: the tests load this file directly.

export interface HedgeOptions {
  maxAttempts: number;
  /** Start another attempt in parallel if none has answered after this long (the slow one keeps running). */
  hedgeAfterMs: number;
  /** After an attempt fails fast with nothing else in flight, wait this long before retrying. */
  retryPauseMs: number;
  /** An error no retry can fix (404, forbidden): reject at once. */
  isFinal: (e: unknown) => boolean;
}

// Hedged request. One hung upstream connection no longer costs a full timeout: a second attempt races it.
// The first attempt to succeed wins and the others are aborted through the signal they were given.
export function hedged<T>(attempt: (n: number, signal: AbortSignal) => Promise<T>, o: HedgeOptions): Promise<T> {
  return new Promise<T>((resolve, reject) => {
    let started = 0;
    let failed = 0;
    let done = false;
    let last: unknown;
    const timers = new Set<ReturnType<typeof setTimeout>>();
    const controllers: AbortController[] = [];

    const later = (fn: () => void, ms: number) => {
      const t = setTimeout(() => {
        timers.delete(t);
        fn();
      }, ms);
      timers.add(t);
    };
    const finish = (fn: () => void) => {
      if (done) return;
      done = true;
      for (const t of timers) clearTimeout(t);
      for (const c of controllers) c.abort();
      fn();
    };
    const launch = () => {
      if (done || started >= o.maxAttempts) return;
      const n = started++;
      const ctl = new AbortController();
      controllers.push(ctl);
      (async () => attempt(n, ctl.signal))().then(
        (v) => finish(() => resolve(v)),
        (e) => {
          if (done) return;
          if (o.isFinal(e)) return finish(() => reject(e));
          last = e;
          failed++;
          if (failed >= o.maxAttempts) return finish(() => reject(last));
          if (failed === started) later(launch, o.retryPauseMs);
        },
      );
    };

    launch();
    later(launch, o.hedgeAfterMs);
  });
}

interface Entry<V> {
  value: V;
  freshUntil: number;
  dropAt: number;
}

export interface CacheHit<V> {
  value: V;
  /** 0 while fresh, otherwise how long ago it went stale. */
  staleForMs: number;
}

// TTL cache that keeps expired entries for a while, so a failing upstream can still be answered with the last good value.
// Whether an old value is acceptable is the reader's call (staleForMs), because the same entry serves different callers.
export class TtlCache<V> {
  private items = new Map<string, Entry<V>>();
  private max: number;
  private keepMs: number;
  constructor(max: number, keepMs: number) {
    this.max = max;
    this.keepMs = keepMs;
  }

  get(key: string, now = Date.now()): CacheHit<V> | undefined {
    const e = this.items.get(key);
    if (!e) return undefined;
    if (now >= e.dropAt) {
      this.items.delete(key);
      return undefined;
    }
    return { value: e.value, staleForMs: Math.max(0, now - e.freshUntil) };
  }

  set(key: string, value: V, ttlMs: number, now = Date.now()): void {
    this.items.delete(key); // re-insert so the oldest write is first in line for eviction
    while (this.items.size >= this.max) {
      const oldest = this.items.keys().next().value;
      if (oldest === undefined) break;
      this.items.delete(oldest);
    }
    this.items.set(key, { value, freshUntil: now + ttlMs, dropAt: now + ttlMs + this.keepMs });
  }

  get size(): number {
    return this.items.size;
  }
}

// Resolves with the promise's value, or undefined if it is not done in time. The timer never outlives the call.
export function raceTimeout<T>(p: Promise<T>, ms: number): Promise<T | undefined> {
  return new Promise((resolve, reject) => {
    const t = setTimeout(() => resolve(undefined), ms);
    p.then(
      (v) => {
        clearTimeout(t);
        resolve(v);
      },
      (e) => {
        clearTimeout(t);
        reject(e);
      },
    );
  });
}
