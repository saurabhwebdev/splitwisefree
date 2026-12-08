import { describe, it, expect } from "vitest";
import { GroupLog, MemoryStore } from "../src/relay";

const ev = (id: string, data = "cipher-" + id) => ({ id, data });

describe("GroupLog", () => {
  it("assigns increasing sequence numbers to new events", async () => {
    const log = new GroupLog(new MemoryStore());
    const res = await log.append([ev("a"), ev("b")]);
    expect(res.accepted).toBe(2);
    const page = await log.list(0, 100);
    expect(page.events.map((e) => [e.seq, e.id])).toEqual([[1, "a"], [2, "b"]]);
  });

  it("ignores an event id it has already stored (idempotent retry)", async () => {
    const log = new GroupLog(new MemoryStore());
    await log.append([ev("a")]);
    const res = await log.append([ev("a"), ev("b")]);
    expect(res.accepted).toBe(1);
    expect((await log.list(0, 100)).events.map((e) => e.id)).toEqual(["a", "b"]);
  });

  it("lists only events after the given cursor, up to the limit", async () => {
    const log = new GroupLog(new MemoryStore());
    await log.append([ev("a"), ev("b"), ev("c")]);
    const page = await log.list(1, 1);
    expect(page.events.map((e) => e.id)).toEqual(["b"]);
    expect(page.next).toBe(2);
    expect(page.more).toBe(true);
  });

  it("returns the same cursor and no events when caught up", async () => {
    const log = new GroupLog(new MemoryStore());
    await log.append([ev("a")]);
    const page = await log.list(1, 10);
    expect(page.events).toEqual([]);
    expect(page.next).toBe(1);
    expect(page.more).toBe(false);
  });

  it("rejects events with a missing id or oversized payload", async () => {
    const log = new GroupLog(new MemoryStore());
    await expect(log.append([{ id: "", data: "x" }])).rejects.toThrow(/invalid event/);
    await expect(log.append([ev("big", "x".repeat(70_000))])).rejects.toThrow(/too large/);
  });
});
