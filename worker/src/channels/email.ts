import type { Channel, Notification } from "../notify";

export interface SmtpServer { host: string; port: number; secure: boolean; username: string; password: string }
export interface OutgoingMail { from: { name: string; email: string }; to: string; subject: string; text: string; html: string }
export type Mailer = (server: SmtpServer, mail: OutgoingMail) => Promise<void>;
export interface EmailEnv {
  SMTP_HOST?: string; SMTP_PORT?: string; SMTP_USER?: string; SMTP_PASSWORD?: string; EMAIL_FROM_NAME?: string; LOGO_URL?: string;
  /** Resend (preferred): API key secret plus the From address, e.g. tabby@ruvizo.com. */
  RESEND_API_KEY?: string; EMAIL_FROM?: string; EMAIL_REPLY_TO?: string;
}
export type Post = (url: string, init: RequestInit) => Promise<Response>;

const EMAIL = /^[^\s@<>"]+@[^\s@<>"]+\.[^\s@<>"]+$/;
export const esc = (s: string) => s.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]!);

/** In every email, because apps before 0.1.12 have no other way to hear about a new version. */
const DOWNLOAD = "https://tabby.ruvizo.com/download";

function html(n: Notification, logo: string): string {
  const F = "Geist,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";
  return `<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${esc(n.title)}</title></head>
<body style="margin:0;padding:0;background:#F7F5F2"><table role="presentation" width="100%" cellpadding="0" cellspacing="0" bgcolor="#F7F5F2"><tr><td align="center" style="padding:24px 12px">
<table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:480px">
<tr><td style="padding:0 4px 14px;font:700 20px/1 ${F};color:#1C1B1A"><img src="${esc(logo)}" width="28" height="28" alt="Tabby" style="display:inline-block;width:28px;height:28px;border:0;border-radius:8px;vertical-align:middle;margin-right:8px">Tabby</td></tr>
<tr><td bgcolor="#FFFFFF" style="border-radius:24px;padding:28px;font:400 16px/1.6 ${F};color:#1C1B1A">
<div style="font:700 22px/1.3 ${F};margin:0 0 8px">${esc(n.title)}</div>${esc(n.body)}${n.group ? `<div style="margin-top:14px;color:#6B6863;font-size:14px">${esc(n.group)}</div>` : ""}</td></tr>
<tr><td align="center" style="padding:16px;font:400 12px/1.6 ${F};color:#6B6863">Sent by Tabby. Change what you get in the app under You › Notifications.<br><a href="${DOWNLOAD}" style="color:#C94F24">Get the latest Tabby</a>. Install it once and it keeps itself up to date.</td></tr>
</table></td></tr></table></body></html>`;
}

const useResend = (env: EmailEnv) => Boolean(env.RESEND_API_KEY && env.EMAIL_FROM && EMAIL.test(env.EMAIL_FROM));

/** Sends through Resend's HTTP API when RESEND_API_KEY and EMAIL_FROM are set, otherwise over SMTP. */
export function emailChannel(env: EmailEnv, mailer: Mailer, post: Post = (u, i) => fetch(u, i)): Channel {
  return {
    id: "email",
    isConfigured: () => useResend(env) || Boolean(env.SMTP_HOST && env.SMTP_USER && env.SMTP_PASSWORD),
    async send(to, n) {
      if (!EMAIL.test(to.address)) throw new Error("bad email address");
      const name = (env.EMAIL_FROM_NAME || "Tabby").replace(/["<>\r\n]/g, "");
      const subject = n.title.replace(/[\r\n]/g, " ").slice(0, 150);
      const text = `${n.body}${n.group ? `\n\n${n.group}` : ""}\n\nSent by Tabby. Get the latest version: ${DOWNLOAD}`;
      const body = html(n, env.LOGO_URL || "https://tabby.ruvizo.com/icon-192.png");
      if (useResend(env)) {
        const res = await post("https://api.resend.com/emails", {
          method: "POST",
          headers: { authorization: `Bearer ${env.RESEND_API_KEY}`, "content-type": "application/json" },
          body: JSON.stringify({ from: `${name} <${env.EMAIL_FROM}>`, to: [to.address], subject, text, html: body, reply_to: env.EMAIL_REPLY_TO || env.EMAIL_FROM }),
        });
        if (!res.ok) throw new Error(`resend ${res.status}`);
        return;
      }
      const port = Number(env.SMTP_PORT || 465);
      await mailer(
        { host: env.SMTP_HOST!, port, secure: port === 465, username: env.SMTP_USER!, password: env.SMTP_PASSWORD! },
        { from: { name, email: env.SMTP_USER! }, to: to.address, subject, text, html: body },
      );
    },
  };
}

/** The real SMTP sender, over Cloudflare sockets. */
export const workerMailer: Mailer = async (s, m) => {
  const { WorkerMailer } = await import("worker-mailer");
  await WorkerMailer.send(
    { host: s.host, port: s.port, secure: s.secure, startTls: !s.secure, credentials: { username: s.username, password: s.password },
      authType: "plain", socketTimeoutMs: 15000, responseTimeoutMs: 15000 },
    { from: m.from, to: m.to, subject: m.subject, text: m.text, html: m.html },
  );
};
