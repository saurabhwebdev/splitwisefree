export interface Stored { seq: number; id: string; data: string; at: number }

/** The subset of Durable Object storage the log needs. */
export interface KV {
  get<T>(key: string): Promise<T | undefined>;
  put(entries: Record<string, unknown>): Promise<void>;
  list<T>(opts: { prefix: string; start?: string; limit?: number }): Promise<Map<string, T>>;
}

export class MemoryStore implements KV {
  private m = new Map<string, unknown>();
  async get<T>(key: string) { return this.m.get(key) as T | undefined; }
  async put(entries: Record<string, unknown>) { for (const [k, v] of Object.entries(entries)) this.m.set(k, v); }
  async list<T>({ prefix, start, limit = Infinity }: { prefix: string; start?: string; limit?: number }) {
    const keys = [...this.m.keys()].filter((k) => k.startsWith(prefix) && (start === undefined || k >= start)).sort();
    return new Map(keys.slice(0, limit).map((k) => [k, this.m.get(k) as T]));
  }
}

export const MAX_EVENT_BYTES = 64 * 1024;
const MAX_ID = 64;
const key = (seq: number) => "e:" + String(seq).padStart(12, "0");

/** An append-only, per-group log of opaque (end-to-end encrypted) events. */
export class GroupLog {
  constructor(private store: KV, private now: () => number = Date.now) {}

  async append(events: { id: string; data: string }[]): Promise<{ accepted: number; last: number }> {
    for (const e of events) {
      if (!e || typeof e.id !== "string" || !e.id || e.id.length > MAX_ID || typeof e.data !== "string") throw new Error("invalid event");
      if (e.data.length > MAX_EVENT_BYTES) throw new Error("event too large");
    }
    let last = (await this.store.get<number>("seq")) ?? 0;
    let accepted = 0;
    const writes: Record<string, unknown> = {};
    for (const e of events) {
      if (writes["id:" + e.id] !== undefined || (await this.store.get<number>("id:" + e.id)) !== undefined) continue;
      last += 1;
      accepted += 1;
      writes["id:" + e.id] = last;
      writes[key(last)] = { seq: last, id: e.id, data: e.data, at: this.now() } satisfies Stored;
    }
    writes.seq = last;
    await this.store.put(writes);
    return { accepted, last };
  }

  async list(after: number, limit: number): Promise<{ events: Stored[]; next: number; more: boolean }> {
    const rows = await this.store.list<Stored>({ prefix: "e:", start: key(after + 1), limit: limit + 1 });
    const all = [...rows.values()];
    const events = all.slice(0, limit);
    return { events, next: events.length ? events[events.length - 1].seq : after, more: all.length > limit };
  }
}
