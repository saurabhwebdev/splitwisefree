import { esc } from "./channels/email";

/** Signing certs allowed to open https://<relay>/j/... links directly (Android App Links). */
export const APP_CERTS = [
  // Current build key. Add the Play/release key here when there is one.
  "DD:BD:C2:EA:3F:2D:5F:D1:49:2C:E3:1D:76:FD:05:2F:0D:CD:1D:E9:D7:6B:74:E3:02:AF:7E:F1:6E:CF:EC:8E",
];

export const assetLinks = () => [{
  relation: ["delegate_permission/common.handle_all_urls"],
  target: { namespace: "android_app", package_name: "com.tabby.app", sha256_cert_fingerprints: APP_CERTS },
}];

/**
 * The page behind an invite link, for when Android doesn't open the app directly.
 * The group key is after '#', so it never reaches this server; the page's own script passes it to the app.
 */
export function invitePage(gid: string, name: string): string {
  const F = "Geist,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";
  const title = name ? `Join ${esc(name)} on Tabby` : "Join a group on Tabby";
  return `<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${title}</title><meta property="og:title" content="${title}"><meta property="og:description" content="Split expenses with friends. Free, private, no ads.">
<meta property="og:image" content="/logo.png"></head>
<body style="margin:0;background:#F7F5F2;font:400 16px/1.5 ${F};color:#1C1B1A">
<main style="max-width:420px;margin:0 auto;padding:56px 24px;text-align:center">
<img src="/logo.png" width="88" height="88" alt="" style="border-radius:24px">
<h1 style="font:700 28px/1.2 ${F};letter-spacing:-.02em;margin:24px 0 8px">${title}</h1>
<p style="color:#6B6863;margin:0 0 28px">Tap below to open the group in the Tabby app.</p>
<a id="open" href="#" style="display:block;background:#F2683C;color:#1C1B1A;text-decoration:none;font-weight:600;padding:16px;border-radius:999px">Open in Tabby</a>
<p style="color:#6B6863;font-size:14px;margin-top:24px">Don't have Tabby yet? <a href="https://tabby.ruvizo.com/download" style="color:#C94F24;font-weight:600">Get it free for Android</a>, install it, then tap this link again.</p>
</main>
<script>
var app = "tabby://join/${encodeURIComponent(gid)}" + location.search + location.hash;
document.getElementById("open").href = app;
if (location.hash.length > 1) location.replace(app);
</script></body></html>`;
}
