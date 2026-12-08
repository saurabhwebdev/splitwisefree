import { describe, it, expect } from "vitest";
import { GroupRoom } from "../src/room";
import { MemoryStore } from "../src/relay";

const day = (d: string) => () => Date.parse(d + "T10:00:00Z");

describe("GroupRoom", () => {
  it("lets the first caller claim the group with their key", async () => {
    const room = new GroupRoom(new MemoryStore());
    expect(await room.authorize("key-hash-1")).toBe(true);
    expect(await room.authorize("key-hash-1")).toBe(true);
  });

  it("refuses a different key once the group is claimed", async () => {
    const room = new GroupRoom(new MemoryStore());
    await room.authorize("key-hash-1");
    expect(await room.authorize("someone-else")).toBe(false);
  });

  it("allows up to the daily notification quota, then refuses", async () => {
    const room = new GroupRoom(new MemoryStore(), day("2026-12-08"), 5);
    expect(await room.takeQuota(3)).toBe(true);
    expect(await room.takeQuota(2)).toBe(true);
    expect(await room.takeQuota(1)).toBe(false);
  });

  it("resets the quota on a new day", async () => {
    const store = new MemoryStore();
    await new GroupRoom(store, day("2026-12-08"), 2).takeQuota(2);
    expect(await new GroupRoom(store, day("2026-12-09"), 2).takeQuota(2)).toBe(true);
  });
});
