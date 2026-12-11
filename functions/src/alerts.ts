import { randomUUID } from "node:crypto";
import { FieldPath, FieldValue } from "firebase-admin/firestore";
import { db } from "./db";
import { HttpError } from "./errors";
import type { AlertKind } from "./alerts-eval";

// Storage layout (built around the free Firestore quota of 50K reads/day):
//   alerts/index   one document: { alerts: { [alertId]: StoredAlert } }  -> the scheduler reads it once per minute
//   installs/{id}  { fcmToken, updatedAt }                                -> read only when an alert fires
// One 1 MiB document holds a few thousand alerts, which is plenty for a hackathon. Shard it if that ever changes.
const INDEX_PATH = "alerts/index";
export const MAX_ACTIVE_PER_INSTALL = 10;
export const MAX_ALERTS_TOTAL = 2000;
const ALERT_ID_RE = /^a[0-9a-f]{32}$/;

export interface StoredAlert {
  id: string;
  installId: string;
  token: string;
  symbol: string;
  name: string;
  kind: AlertKind;
  threshold: number;
  createdAt: number;
  firedAt: number | null;
  firedValue: number | null;
  /** Swap shortcut: the push carries a "Buy 1 SOL" action. Absent on alerts created before the shortcut existed. */
  swap?: boolean;
}

export function assertAlertId(id: string | undefined): string {
  if (!id || !ALERT_ID_RE.test(id)) throw new HttpError(400, "bad_alert_id", "Not a valid alert id.");
  return id;
}

export async function loadAlerts(): Promise<StoredAlert[]> {
  const snap = await db().doc(INDEX_PATH).get();
  return Object.values((snap.data()?.alerts ?? {}) as Record<string, StoredAlert>);
}

export async function listAlerts(installId: string): Promise<StoredAlert[]> {
  return (await loadAlerts()).filter((a) => a.installId === installId).sort((a, b) => b.createdAt - a.createdAt);
}

export async function createAlert(
  installId: string,
  input: { token: string; symbol: string; name: string; kind: AlertKind; threshold: number; swap: boolean },
): Promise<StoredAlert> {
  const ref = db().doc(INDEX_PATH);
  const alert: StoredAlert = {
    id: "a" + randomUUID().replace(/-/g, ""),
    installId,
    ...input,
    createdAt: Date.now(),
    firedAt: null,
    firedValue: null,
  };
  return db().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const all = Object.values((snap.data()?.alerts ?? {}) as Record<string, StoredAlert>);
    if (all.filter((a) => a.installId === installId && a.firedAt === null).length >= MAX_ACTIVE_PER_INSTALL) {
      throw new HttpError(409, "alert_limit", `You can have up to ${MAX_ACTIVE_PER_INSTALL} active alerts.`);
    }
    if (all.length >= MAX_ALERTS_TOTAL) throw new HttpError(503, "alerts_full", "Alerts are full right now, try later.");
    tx.set(ref, { alerts: { [alert.id]: alert } }, { merge: true });
    return alert;
  });
}

export async function deleteAlert(installId: string, id: string): Promise<void> {
  const ref = db().doc(INDEX_PATH);
  await db().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const a = ((snap.data()?.alerts ?? {}) as Record<string, StoredAlert>)[id];
    if (!a || a.installId !== installId) throw new HttpError(404, "alert_not_found", "Alert not found.");
    tx.update(ref, new FieldPath("alerts", id), FieldValue.delete());
  });
}

// Marks alerts as fired inside a transaction and returns only the ones this run actually fired
// (an alert deleted or already fired in the meantime is skipped, so no zombie entries and no double pushes).
export async function markFired(fired: { id: string; value: number }[], now: number): Promise<string[]> {
  if (fired.length === 0) return [];
  const ref = db().doc(INDEX_PATH);
  return db().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const alerts = (snap.data()?.alerts ?? {}) as Record<string, StoredAlert>;
    const ids: string[] = [];
    for (const f of fired) {
      const a = alerts[f.id];
      if (!a || a.firedAt !== null) continue;
      tx.update(ref, new FieldPath("alerts", f.id, "firedAt"), now, new FieldPath("alerts", f.id, "firedValue"), f.value);
      ids.push(f.id);
    }
    return ids;
  });
}

export async function purgeAlerts(ids: string[]): Promise<void> {
  if (ids.length === 0) return;
  const ref = db().doc(INDEX_PATH);
  const args: unknown[] = [];
  for (const id of ids) args.push(new FieldPath("alerts", id), FieldValue.delete());
  const [first, second, ...rest] = args;
  await ref.update(first as FieldPath, second, ...rest);
}

export async function registerDevice(installId: string, fcmToken: string): Promise<void> {
  await db().doc(`installs/${installId}`).set({ fcmToken, updatedAt: Date.now() }, { merge: true });
}
