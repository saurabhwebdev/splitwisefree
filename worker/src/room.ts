import { GroupLog, type KV } from "./relay";

/** One group's state on the relay: its encrypted log, who may use it, and its notification budget. */
export class GroupRoom extends GroupLog {
  constructor(private kv: KV, private clock: () => number = Date.now, private dailyQuota = 100) { super(kv, clock); }

  /** The first key seen claims the group; after that only the same key is accepted. */
  async authorize(keyHash: string): Promise<boolean> {
    const owner = await this.kv.get<string>("key");
    if (owner === undefined) { await this.kv.put({ key: keyHash }); return true; }
    return owner === keyHash;
  }

  async takeQuota(n: number): Promise<boolean> {
    const today = new Date(this.clock()).toISOString().slice(0, 10);
    const q = (await this.kv.get<{ day: string; used: number }>("quota")) ?? { day: today, used: 0 };
    const used = q.day === today ? q.used : 0;
    if (used + n > this.dailyQuota) return false;
    await this.kv.put({ quota: { day: today, used: used + n } });
    return true;
  }
}
