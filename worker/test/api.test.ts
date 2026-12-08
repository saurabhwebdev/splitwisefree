import { describe, it, expect } from "vitest";
import { handle, type Deps } from "../src/api";
import { GroupRoom } from "../src/room";
import { MemoryStore } from "../src/relay";
import type { Channel } from "../src/notify";

const GID = "g_0123456789abcdef";
const KEY = "k".repeat(43);

function setup() {
  const rooms = new Map<string, GroupRoom>();
  const sent: string[] = [];
  const ch: Channel = { id: "email", isConfigured: () => true, send: async (to) => { sent.push(to.address); } };
  const deps: Deps = {
    room: (gid) => { if (!rooms.has(gid)) rooms.set(gid, new GroupRoom(new MemoryStore(), Date.now, 3)); return rooms.get(gid)!; },
    channels: () => [ch],
  };
  const call = (method: string, path: string, body?: unknown, key = KEY) =>
    handle(new Request("https://t.test" + path, {
      method, headers: { authorization: `Bearer ${key}`, "content-type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    }), deps);
  return { call, sent };
}

describe("api", () => {
  it("answers a health check", async () => {
    const { call } = setup();
    const r = await call("GET", "/health");
    expect(r.status).toBe(200);
  });

  it("serves the cat logo as a cacheable PNG for emails", async () => {
    const { call } = setup();
    const r = await call("GET", "/logo.png");
    expect(r.status).toBe(200);
    expect(r.headers.get("content-type")).toBe("image/png");
    expect(r.headers.get("cache-control")).toContain("max-age");
    const b = new Uint8Array(await r.arrayBuffer());
    expect([...b.slice(1, 4)].map((x) => String.fromCharCode(x)).join("")).toBe("PNG");
  });

  it("serves an invite page that hands the link to the app without seeing the key", async () => {
    const { call } = setup();
    const r = await call("GET", "/j/g_0123456789abcdef?n=Goa%20trip");
    expect(r.status).toBe(200);
    expect(r.headers.get("content-type")).toContain("text/html");
    const html = await r.text();
    expect(html).toContain("tabby://join/");
    expect(html).toContain("location.hash");
    expect(html).toContain("Open in Tabby");
  });

  it("rejects an invite page for a bad group id", async () => {
    const { call } = setup();
    expect((await call("GET", "/j/bad%20id")).status).toBe(404);
  });

  it("publishes Android app links for the Tabby app", async () => {
    const { call } = setup();
    const r = await call("GET", "/.well-known/assetlinks.json");
    expect(r.status).toBe(200);
    const body = await r.json() as { target: { package_name: string; sha256_cert_fingerprints: string[] } }[];
    expect(body[0].target.package_name).toBe("com.tabby.app");
    expect(body[0].target.sha256_cert_fingerprints[0]).toMatch(/^([0-9A-F]{2}:){31}[0-9A-F]{2}$/);
  });

  it("stores events and returns them after a cursor", async () => {
    const { call } = setup();
    const put = await call("POST", `/v1/groups/${GID}/events`, { events: [{ id: "e1", data: "c1" }, { id: "e2", data: "c2" }] });
    expect(put.status).toBe(200);
    expect(await put.json()).toEqual({ accepted: 2, last: 2 });
    const get = await call("GET", `/v1/groups/${GID}/events?after=1`);
    const body = await get.json() as { events: { id: string }[]; next: number };
    expect(body.events.map((e) => e.id)).toEqual(["e2"]);
    expect(body.next).toBe(2);
  });

  it("rejects a caller without the group's key", async () => {
    const { call } = setup();
    await call("POST", `/v1/groups/${GID}/events`, { events: [{ id: "e1", data: "c1" }] });
    expect((await call("GET", `/v1/groups/${GID}/events`, undefined, "x".repeat(43))).status).toBe(401);
    expect((await call("GET", `/v1/groups/${GID}/events`, undefined, "")).status).toBe(401);
  });

  it("rejects a malformed group id", async () => {
    const { call } = setup();
    expect((await call("GET", "/v1/groups/../events")).status).toBe(404);
    expect((await call("GET", "/v1/groups/bad!id/events")).status).toBe(400);
  });

  it("sends a notification and counts it against the group's daily quota", async () => {
    const { call, sent } = setup();
    const note = { title: "Asha added Dinner", body: "You owe ₹450.", to: [{ channel: "email", address: "a@x.test" }, { channel: "email", address: "b@x.test" }] };
    const r = await call("POST", `/v1/groups/${GID}/notify`, note);
    expect(r.status).toBe(200);
    expect(await r.json()).toEqual({ sent: 2, skipped: 0, failed: 0 });
    expect(sent).toEqual(["a@x.test", "b@x.test"]);
    expect((await call("POST", `/v1/groups/${GID}/notify`, note)).status).toBe(429);
  });

  it("rejects a notification with too many recipients or no title", async () => {
    const { call } = setup();
    const many = Array.from({ length: 21 }, (_, i) => ({ channel: "email", address: `p${i}@x.test` }));
    expect((await call("POST", `/v1/groups/${GID}/notify`, { title: "t", body: "b", to: many })).status).toBe(400);
    expect((await call("POST", `/v1/groups/${GID}/notify`, { title: "", body: "b", to: [] })).status).toBe(400);
  });
});
