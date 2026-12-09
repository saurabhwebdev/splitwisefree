import { DurableObject } from "cloudflare:workers";
import { handle } from "./api";
import { GroupRoom } from "./room";
import { emailChannel, workerMailer, type EmailEnv } from "./channels/email";
import { pushChannel, type PushEnv } from "./channels/push";
import type { KV } from "./relay";

export interface Env extends EmailEnv, PushEnv {
  GROUPS: DurableObjectNamespace<TabbyGroup>;
  NOTIFY_DAILY_QUOTA?: string;
}

/** One Durable Object per group. It only ever sees ciphertext. */
export class TabbyGroup extends DurableObject<Env> {
  private room: GroupRoom;
  constructor(ctx: DurableObjectState, env: Env) {
    super(ctx, env);
    this.room = new GroupRoom(ctx.storage as unknown as KV, Date.now, Number(env.NOTIFY_DAILY_QUOTA || 100));
  }
  authorize(keyHash: string) { return this.room.authorize(keyHash); }
  takeQuota(n: number) { return this.room.takeQuota(n); }
  append(events: { id: string; data: string }[]) { return this.room.append(events); }
  list(after: number, limit: number) { return this.room.list(after, limit); }
}

export default {
  async fetch(req: Request, env: Env): Promise<Response> {
    try {
      return await handle(req, {
        room: (gid) => env.GROUPS.get(env.GROUPS.idFromName(gid)),
        channels: () => [emailChannel(env, workerMailer), pushChannel(env)],
      });
    } catch (e) {
      console.error(e);
      return new Response(JSON.stringify({ error: "server error" }), { status: 500, headers: { "content-type": "application/json" } });
    }
  },
} satisfies ExportedHandler<Env>;
