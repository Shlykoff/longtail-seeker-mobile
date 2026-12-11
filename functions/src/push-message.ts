import type { Message } from "firebase-admin/messaging";

export interface PushItem {
  installId: string;
  title: string;
  body: string;
  data: Record<string, string>;
  /**
   * Send `data` only (title and body ride along inside it). With a `notification` block Android draws the notification itself when the app is
   * in the background, so the app could not add the "Buy 1 SOL" action. Data-only messages always reach the app, which builds the notification.
   */
  dataOnly?: boolean;
}

export function buildMessage(i: PushItem, token: string): Message {
  if (i.dataOnly) return { token, data: { ...i.data, title: i.title, body: i.body }, android: { priority: "high" } };
  return { token, notification: { title: i.title, body: i.body }, data: i.data, android: { priority: "high", notification: { channelId: "alerts" } } };
}
