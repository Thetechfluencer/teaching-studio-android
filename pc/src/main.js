import html from "../Teaching-Studio.html" with { type: "text" };
const server = Bun.serve({
  port: 0, hostname: "127.0.0.1",
  fetch(req) {
    return new Response(html, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
  }
});
const url = "http://127.0.0.1:" + server.port + "/";
console.log("Teaching Studio PC is running at " + url);
console.log("Keep this window open while teaching. Close it to stop the app.");
try {
  if (process.platform === "win32") Bun.spawn(["cmd", "/c", "start", "", url]);
  else if (process.platform === "darwin") Bun.spawn(["open", url]);
  else Bun.spawn(["xdg-open", url]);
} catch (e) { console.log("Open this address in your browser: " + url); }
