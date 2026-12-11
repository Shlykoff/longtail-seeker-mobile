// Local copy of the backend for phone testing. From functions/: npm run build && node --env-file=.env scripts/local-api.cjs
// Then: adb reverse tcp:8787 tcp:8787, and build the app with -PtailApiBase=http://localhost:8787/v1.
// /alerts and /device need Firestore: run the emulator and set FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 GCLOUD_PROJECT=demo-tail.
const http = require("node:http");
const { handleRequest } = require("../lib/http.js");
http.createServer(async (req, res) => {
  let body = null;
  if (req.method !== "GET") { const chunks = []; for await (const c of req) chunks.push(c); try { body = JSON.parse(Buffer.concat(chunks).toString() || "null"); } catch { body = null; } }
  const t = Date.now();
  const r = await handleRequest({ method: req.method, url: req.url, headers: req.headers, body, ip: req.socket.remoteAddress || "local" });
  const json = Buffer.from(JSON.stringify(r.body));
  console.log(req.method, req.url.slice(0, 110), r.status, Date.now() - t + "ms", json.length + "B");
  res.writeHead(r.status, { "content-type": "application/json" });
  res.end(json);
}).listen(8787, () => console.log("local api on :8787"));
