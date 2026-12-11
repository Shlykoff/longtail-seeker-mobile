import { FieldValue } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { logger } from "firebase-functions/v2";
import { db } from "./db";
import { buildMessage, type PushItem } from "./push-message";

export type { PushItem };

const DEAD_TOKEN_CODES = new Set(["messaging/registration-token-not-registered", "messaging/invalid-registration-token"]);

// FCM under the project's service account. Dead tokens are dropped so we stop paying to send to them.
export async function sendPushes(items: PushItem[]): Promise<void> {
  if (items.length === 0) return;
  const firestore = db();
  const installIds = [...new Set(items.map((i) => i.installId))];
  const docs = await firestore.getAll(...installIds.map((id) => firestore.doc(`installs/${id}`)));
  const tokenOf = new Map<string, string>();
  for (const d of docs) {
    const t = d.data()?.fcmToken;
    if (typeof t === "string" && t !== "") tokenOf.set(d.id, t);
  }

  const sendable = items.filter((i) => tokenOf.has(i.installId));
  if (sendable.length === 0) return;

  const res = await getMessaging().sendEach(
    sendable.map((i) => buildMessage(i, tokenOf.get(i.installId)!)),
  );

  await Promise.all(
    res.responses.map(async (r, idx) => {
      if (r.success) return;
      const code = r.error?.code ?? "unknown";
      logger.warn("push failed", { code });
      if (DEAD_TOKEN_CODES.has(code)) {
        await firestore.doc(`installs/${sendable[idx].installId}`).update({ fcmToken: FieldValue.delete() }).catch(() => undefined);
      }
    }),
  );
}
