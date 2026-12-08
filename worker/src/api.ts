import { dispatch, type Channel, type Recipient } from "./notify";
import type { GroupRoom } from "./room";
import { logoPng } from "./logo";
import { assetLinks, invitePage } from "./invite";

export type RoomApi = Pick<GroupRoom, "authorize" | "takeQuota" | "append" | "list">;
export interface Deps { room(gid: string): RoomApi; channels(): Channel[] }

const GID = /^[A-Za-z0-9_-]{8,64}$/;
const MAX_RECIPIENTS = 20;

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json; charset=utf-8", "access-control-allow-origin": "*" } });
const err = (status: number, error: string) => json({ error }, status);

async function sha256(s: string) {
  const d = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s)));
  return [...d].map((b) => b.toString(16).padStart(2, "0")).join("");
}

export async function handle(req: Request, deps: Deps): Promise<Response> {
  const url = new URL(req.url);
  if (url.pathname === "/health") return json({ ok: true, app: "tabby" });
  if (url.pathname === "/logo.png")
    return new Response(logoPng(), { headers: { "content-type": "image/png", "cache-control": "public, max-age=604800, immutable" } });

  if (url.pathname === "/.well-known/assetlinks.json") return json(assetLinks());
  const inv = url.pathname.match(/^\/j\/([^/]+)$/);
  if (inv && GID.test(inv[1]))
    return new Response(invitePage(inv[1], (url.searchParams.get("n") ?? "").slice(0, 60)), {
      headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store", "referrer-policy": "no-referrer" },
    });

  const m = url.pathname.match(/^\/v1\/groups\/([^/]+)\/(events|notify)$/);
  if (!m) return err(404, "not found");
  const [, gid, action] = m;
  if (!GID.test(gid)) return err(400, "bad group id");

  const key = (req.headers.get("authorization") ?? "").replace(/^Bearer\s+/i, "");
  if (key.length < 32 || key.length > 256) return err(401, "missing key");
  const room = deps.room(gid);
  if (!(await room.authorize(await sha256(key)))) return err(401, "wrong key");

  try {
    if (action === "events" && req.method === "GET") {
      const after = Math.max(0, Number(url.searchParams.get("after") ?? 0) || 0);
      const limit = Math.min(500, Math.max(1, Number(url.searchParams.get("limit") ?? 200) || 200));
      return json(await room.list(after, limit));
    }
    if (action === "events" && req.method === "POST") {
      const body = (await req.json()) as { events?: { id: string; data: string }[] };
      if (!Array.isArray(body.events) || body.events.length > 200) return err(400, "events must be a list of up to 200");
      return json(await room.append(body.events));
    }
    if (action === "notify" && req.method === "POST") {
      const b = (await req.json()) as { title?: string; body?: string; group?: string; to?: Recipient[] };
      if (!b.title || typeof b.title !== "string" || typeof b.body !== "string" || !Array.isArray(b.to)) return err(400, "title, body and to are required");
      if (b.to.length > MAX_RECIPIENTS) return err(400, `at most ${MAX_RECIPIENTS} recipients`);
      if (!(await room.takeQuota(b.to.length))) return err(429, "daily notification limit reached");
      return json(await dispatch(deps.channels(), { title: b.title.slice(0, 150), body: b.body.slice(0, 2000), group: b.group?.slice(0, 80) }, b.to));
    }
  } catch (e) {
    const msg = (e as Error).message;
    if (/invalid event|too large|JSON/i.test(msg)) return err(400, msg);
    throw e;
  }
  return err(405, "method not allowed");
}
