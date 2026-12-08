export interface Notification { title: string; body: string; group?: string }
export interface Recipient { channel: string; address: string }
/** One way of reaching people. Add a channel by writing one of these and registering it. */
export interface Channel {
  id: string;
  isConfigured(): boolean;
  send(to: Recipient, n: Notification): Promise<void>;
}

export async function dispatch(channels: Channel[], n: Notification, to: Recipient[]) {
  const byId = new Map(channels.map((c) => [c.id, c]));
  const res = { sent: 0, skipped: 0, failed: 0 };
  for (const r of to) {
    const ch = byId.get(r.channel);
    if (!ch || !ch.isConfigured()) { res.skipped++; continue; }
    try { await ch.send(r, n); res.sent++; }
    catch (e) { res.failed++; console.warn(`[notify] ${r.channel} failed: ${(e as Error).message}`); }
  }
  return res;
}
