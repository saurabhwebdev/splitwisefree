import { describe, it, expect } from "vitest";
import { dispatch, type Channel } from "../src/notify";
import { pushChannel } from "../src/channels/push";

async function serviceAccount() {
  const k = (await crypto.subtle.generateKey({ name: "RSASSA-PKCS1-v1_5", modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256" }, true, ["sign", "verify"])) as CryptoKeyPair;
  const der = new Uint8Array((await crypto.subtle.exportKey("pkcs8", k.privateKey)) as ArrayBuffer);
  const b64 = btoa(String.fromCharCode(...der)).replace(/(.{64})/g, "$1\n");
  return JSON.stringify({ project_id: "tabby-test", client_email: "sa@tabby-test.iam.gserviceaccount.com", private_key: `-----BEGIN PRIVATE KEY-----\n${b64}\n-----END PRIVATE KEY-----\n`, token_uri: "https://oauth2.googleapis.com/token" });
}

describe("dispatch", () => {
  it("uses a recipient's own body when the note carries one per person", async () => {
    const got: string[] = [];
    const ch: Channel = { id: "email", isConfigured: () => true, send: async (_to, n) => { got.push(n.body); } };
    await dispatch([ch], { title: "t", body: "shared" }, [{ channel: "email", address: "a@x.test", body: "You owe 1" }, { channel: "email", address: "b@x.test" }]);
    expect(got).toEqual(["You owe 1", "shared"]);
  });
});

describe("push channel", () => {
  it("is off until the Firebase service account is set", () => {
    expect(pushChannel({}).isConfigured()).toBe(false);
  });

  it("signs in once with the service account, then sends each push through FCM", async () => {
    const calls: { url: string; body: string; auth?: string }[] = [];
    const fake = (async (url: string, init: RequestInit) => {
      calls.push({ url, body: String(init.body), auth: (init.headers as Record<string, string>)?.authorization });
      if (url.includes("oauth2")) return new Response(JSON.stringify({ access_token: "ya29.test", expires_in: 3600 }));
      return new Response("{}");
    }) as unknown as typeof fetch;
    const ch = pushChannel({ FCM_SERVICE_ACCOUNT: await serviceAccount() }, fake);
    expect(ch.isConfigured()).toBe(true);
    await ch.send({ channel: "push", address: "tok1-abcdefghijklmnopqrstuvwxyz" }, { title: "Asha added Dinner", body: "You owe ₹450", group: "Goa" });
    await ch.send({ channel: "push", address: "tok2-abcdefghijklmnopqrstuvwxyz" }, { title: "Hi", body: "Again" });
    expect(calls.filter((c) => c.url.includes("oauth2")).length).toBe(1);
    const sends = calls.filter((c) => c.url.includes("fcm.googleapis.com/v1/projects/tabby-test/messages:send"));
    expect(sends.length).toBe(2);
    expect(sends[0].auth).toBe("Bearer ya29.test");
    expect(JSON.parse(sends[0].body).message.token).toBe("tok1-abcdefghijklmnopqrstuvwxyz");
    expect(JSON.parse(sends[0].body).message.notification.title).toBe("Asha added Dinner");
  });

  it("fails loudly when FCM refuses, so the dispatcher counts it", async () => {
    const fake = (async (url: string) => url.includes("oauth2") ? new Response(JSON.stringify({ access_token: "a", expires_in: 3600 })) : new Response("nope", { status: 404 })) as unknown as typeof fetch;
    const ch = pushChannel({ FCM_SERVICE_ACCOUNT: await serviceAccount() }, fake);
    await expect(ch.send({ channel: "push", address: "gone" }, { title: "t", body: "b" })).rejects.toThrow();
  });
});
