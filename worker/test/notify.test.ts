import { describe, it, expect } from "vitest";
import { dispatch, type Channel, type Notification } from "../src/notify";
import { emailChannel, type Mailer } from "../src/channels/email";

const note: Notification = { title: "Asha added Dinner", body: "You owe ₹450 in Goa trip.", group: "Goa trip" };

const fakeChannel = (id: string, configured = true) => {
  const sent: string[] = [];
  const ch: Channel = { id, isConfigured: () => configured, send: async (to) => { sent.push(to.address); } };
  return { ch, sent };
};

describe("dispatch", () => {
  it("sends to each recipient on each channel they chose", async () => {
    const email = fakeChannel("email");
    const push = fakeChannel("push");
    const res = await dispatch([email.ch, push.ch], note, [
      { channel: "email", address: "a@x.test" },
      { channel: "push", address: "tok1" },
      { channel: "email", address: "b@x.test" },
    ]);
    expect(email.sent).toEqual(["a@x.test", "b@x.test"]);
    expect(push.sent).toEqual(["tok1"]);
    expect(res).toEqual({ sent: 3, skipped: 0, failed: 0 });
  });

  it("skips recipients whose channel is unknown or not configured", async () => {
    const sms = fakeChannel("sms", false);
    const res = await dispatch([sms.ch], note, [
      { channel: "sms", address: "+910000000000" },
      { channel: "whatsapp", address: "+910000000000" },
    ]);
    expect(sms.sent).toEqual([]);
    expect(res).toEqual({ sent: 0, skipped: 2, failed: 0 });
  });

  it("keeps going when one send fails", async () => {
    const bad: Channel = { id: "email", isConfigured: () => true, send: async () => { throw new Error("smtp down"); } };
    const push = fakeChannel("push");
    const res = await dispatch([bad, push.ch], note, [
      { channel: "email", address: "a@x.test" },
      { channel: "push", address: "tok1" },
    ]);
    expect(res).toEqual({ sent: 1, skipped: 0, failed: 1 });
  });
});

describe("email channel", () => {
  const env = { SMTP_HOST: "smtp.test", SMTP_PORT: "465", SMTP_USER: "me@x.test", SMTP_PASSWORD: "pw", EMAIL_FROM_NAME: "Tabby" };

  it("is configured only when host, user and password are set", () => {
    expect(emailChannel(env, async () => {}).isConfigured()).toBe(true);
    expect(emailChannel({ ...env, SMTP_PASSWORD: "" }, async () => {}).isConfigured()).toBe(false);
  });

  it("sends from the Tabby name on the configured address, with text and html", async () => {
    const calls: Parameters<Mailer>[] = [];
    const ch = emailChannel(env, async (...a) => { calls.push(a); });
    await ch.send({ channel: "email", address: "friend@x.test" }, note);
    const [server, mail] = calls[0];
    expect(server).toMatchObject({ host: "smtp.test", port: 465, secure: true, username: "me@x.test", password: "pw" });
    expect(mail.from).toEqual({ name: "Tabby", email: "me@x.test" });
    expect(mail.to).toBe("friend@x.test");
    expect(mail.subject).toBe("Asha added Dinner");
    expect(mail.text).toContain("You owe ₹450 in Goa trip.");
    expect(mail.html).toContain("Tabby");
  });

  it("shows the cat logo as a hosted PNG image, not an empty box", async () => {
    const calls: Parameters<Mailer>[] = [];
    const ch = emailChannel({ ...env, LOGO_URL: "https://relay.test/logo.png" }, async (...a) => { calls.push(a); });
    await ch.send({ channel: "email", address: "asha@example.com" }, { title: "Hi", body: "x" });
    expect(calls[0][1].html).toContain('<img src="https://relay.test/logo.png"');
    expect(calls[0][1].html).toContain('alt="Tabby"');
  });

  it("escapes html in the notification text", async () => {
    const calls: Parameters<Mailer>[] = [];
    const ch = emailChannel(env, async (...a) => { calls.push(a); });
    await ch.send({ channel: "email", address: "f@x.test" }, { ...note, body: "<script>x</script>" });
    expect(calls[0][1].html).not.toContain("<script>");
    expect(calls[0][1].html).toContain("&lt;script&gt;");
  });

  it("refuses an address that is not an email", async () => {
    const ch = emailChannel(env, async () => {});
    await expect(ch.send({ channel: "email", address: "not-an-email" }, note)).rejects.toThrow(/address/);
  });
});

describe("email channel via Resend", () => {
  const env = { RESEND_API_KEY: "re_test", EMAIL_FROM: "tabby@ruvizo.com", EMAIL_REPLY_TO: "tabby@ruvizo.com", EMAIL_FROM_NAME: "Tabby" };

  it("is configured with a Resend key and From address, even without SMTP", () => {
    expect(emailChannel(env, async () => {}).isConfigured()).toBe(true);
    expect(emailChannel({ ...env, EMAIL_FROM: "" }, async () => {}).isConfigured()).toBe(false);
  });

  it("posts to the Resend API from Tabby <tabby@ruvizo.com> and never uses SMTP", async () => {
    const posts: [string, RequestInit][] = [];
    let smtp = 0;
    const ch = emailChannel(env, async () => { smtp++; }, async (u, i) => { posts.push([u, i]); return new Response("{}", { status: 200 }); });
    await ch.send({ channel: "email", address: "friend@x.test" }, { title: "Asha added Dinner", body: "You owe ₹450.", group: "Goa trip" });
    expect(smtp).toBe(0);
    expect(posts[0][0]).toBe("https://api.resend.com/emails");
    expect((posts[0][1].headers as Record<string, string>).authorization).toBe("Bearer re_test");
    const body = JSON.parse(posts[0][1].body as string);
    expect(body).toMatchObject({ from: "Tabby <tabby@ruvizo.com>", to: ["friend@x.test"], subject: "Asha added Dinner", reply_to: "tabby@ruvizo.com" });
    expect(body.text).toContain("You owe ₹450.");
    expect(body.html).toContain("Tabby");
  });

  it("links to the latest Tabby in every email, since older apps can't hear about it any other way", async () => {
    let body: { html: string; text: string } | undefined;
    const ch = emailChannel(env, async () => {}, async (_u, i) => { body = JSON.parse(i.body as string); return new Response("{}", { status: 200 }); });
    await ch.send({ channel: "email", address: "friend@x.test" }, { title: "Hi", body: "x" });
    expect(body!.html).toContain('href="https://tabby.ruvizo.com/download"');
    expect(body!.text).toContain("https://tabby.ruvizo.com/download");
  });

  it("fails loudly when Resend refuses, so dispatch counts it as failed", async () => {
    const ch = emailChannel(env, async () => {}, async () => new Response("no", { status: 422 }));
    await expect(ch.send({ channel: "email", address: "f@x.test" }, { title: "Hi", body: "x" })).rejects.toThrow("resend 422");
  });
});
