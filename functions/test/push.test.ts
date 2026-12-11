import { test } from "node:test";
import assert from "node:assert/strict";
import { buildMessage } from "../src/push-message.ts";

const item = { installId: "i", title: "WOJAK above $0.03", body: "Now $0.031", data: { type: "alert", token: "T", swap: "1" } };

test("a plain alert carries a notification block so Android shows it even when the app is closed", () => {
  const m = buildMessage({ ...item, data: { type: "alert", token: "T" } }, "fcm");
  assert.deepEqual(m.notification, { title: item.title, body: item.body });
  assert.equal(m.android?.notification?.channelId, "alerts");
});

test("a swap alert is data-only, with title and body inside data for the app to draw the Buy action", () => {
  const m = buildMessage({ ...item, dataOnly: true }, "fcm");
  assert.equal(m.notification, undefined);
  assert.deepEqual(m.data, { type: "alert", token: "T", swap: "1", title: item.title, body: item.body });
  assert.equal(m.android?.priority, "high");
});
