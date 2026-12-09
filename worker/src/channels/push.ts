import type { Channel } from "../notify";

/** Set FCM_SERVICE_ACCOUNT (the Firebase service account JSON) as a Worker secret to switch push on. Until then it is off. */
export interface PushEnv { FCM_SERVICE_ACCOUNT?: string }
interface Account { project_id: string; client_email: string; private_key: string; token_uri?: string }

const b64url = (b: ArrayBuffer | Uint8Array) =>
  btoa(String.fromCharCode(...new Uint8Array(b instanceof Uint8Array ? b : new Uint8Array(b)))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const enc = (o: unknown) => b64url(new TextEncoder().encode(JSON.stringify(o)));

/** One Google access token per Worker instance, reused for about an hour: one sign-in, not one per push. */
let cached: { email: string; token: string; until: number } | undefined;

async function accessToken(sa: Account, fetcher: typeof fetch): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  if (cached && cached.email === sa.client_email && cached.until > now + 60) return cached.token;
  const uri = sa.token_uri || "https://oauth2.googleapis.com/token";
  const unsigned = `${enc({ alg: "RS256", typ: "JWT" })}.${enc({ iss: sa.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging", aud: uri, iat: now, exp: now + 3600 })}`;
  const pem = sa.private_key.replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned));
  const res = await fetcher(uri, {
    method: "POST", headers: { "content-type": "application/x-www-form-urlencoded" },
    body: `grant_type=${encodeURIComponent("urn:ietf:params:oauth:grant-type:jwt-bearer")}&assertion=${unsigned}.${b64url(sig)}`,
  });
  if (!res.ok) throw new Error(`google sign-in ${res.status}`);
  const t = (await res.json()) as { access_token: string; expires_in?: number };
  cached = { email: sa.client_email, token: t.access_token, until: now + (t.expires_in ?? 3600) };
  return t.access_token;
}

export function pushChannel(env: PushEnv, fetcher: typeof fetch = fetch): Channel {
  const account = (): Account | undefined => {
    try { const a = JSON.parse(env.FCM_SERVICE_ACCOUNT || "") as Account; return a.project_id && a.client_email && a.private_key ? a : undefined; }
    catch { return undefined; }
  };
  return {
    id: "push",
    isConfigured: () => account() !== undefined,
    async send(to, n) {
      const sa = account()!;
      if (!/^[\w:.-]{20,4096}$/.test(to.address)) throw new Error("bad push token");
      const res = await fetcher(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
        method: "POST",
        headers: { authorization: `Bearer ${await accessToken(sa, fetcher)}`, "content-type": "application/json" },
        body: JSON.stringify({ message: { token: to.address, notification: { title: n.title, body: n.group ? `${n.body}` : n.body },
          android: { priority: "high", notification: { channel_id: "tabby", tag: n.group || undefined } } } }),
      });
      if (!res.ok) throw new Error(`fcm ${res.status}`);
    },
  };
}
