# Tabby architecture

## Principles

- **Local-first.** Every phone is the source of truth for its own data. There is no central database to run or maintain.
- **Tiny, free backend.** One Cloudflare Worker on the free tier. It relays sync changes and sends notifications. It never needs to understand the expense data.
- **No accounts by default.** Devices get an anonymous ID. Groups are joined by invite link or QR code. An email address is optional and only used for notifications.

## Components

```
 Phone A (Android)                 Cloudflare Worker (free)              Phone B
 â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”            â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”        â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”
 â”‚ UI                â”‚            â”‚ /sync    change relay    â”‚        â”‚           â”‚
 â”‚ Local DB          â”‚â”€â”€changesâ”€â”€â–¶â”‚ /notify  notification    â”‚â”€â”€pushâ”€â–¶â”‚ same app  â”‚
 â”‚ Sync engine       â”‚â—€â”€changesâ”€â”€â”€â”‚          dispatcher      â”‚        â”‚           â”‚
 â”‚ Notification prefsâ”‚            â”‚ Durable Object / KV per  â”‚        â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜
 â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜            â”‚ group (encrypted log)    â”‚
                                  â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”¬â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜
                                               â”‚ channels
                         â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”¬â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”¼â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”¬â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”
                         â–¼          â–¼          â–¼          â–¼           â–¼
                       Email      Push        SMS      WhatsApp     (future)
                      (SMTP)  (Firebase FCM)
```

### On the phone
- Local database holds groups, members, expenses, splits, settlements and the activity log.
- Every change is an append-only event (id, group, author device, timestamp, payload). Balances are computed from events, so merging is simple and conflict-safe.
- The sync engine pushes new events to the Worker and pulls events it has not seen.
- Events are end-to-end encrypted with a per-group key that travels inside the invite link or QR code. The Worker only stores ciphertext.

### Sync relay (Worker)
- One Durable Object (or KV namespace) per group holds the encrypted event log with a cursor.
- Endpoints: `POST /groups/:id/events` and `GET /groups/:id/events?after=<cursor>`.
- Old events can be compacted once all members have pulled them, which keeps usage inside the free tier.

## Notification service

A pluggable dispatcher in the Worker. The phone sends a small, non-sensitive notification request (for example "Asha added Dinner, you owe â‚¹450"). The dispatcher fans it out to each recipient's enabled channels.

```ts
interface NotificationChannel {
  id: "email" | "push" | "sms" | "whatsapp" | string;
  isConfigured(env: Env): boolean;
  send(env: Env, to: Recipient, msg: Notification): Promise<void>;
}
```

New channels are added by writing one adapter and registering it. Each member chooses which channels they want in the app.

| Channel   | Provider (planned)                     | Status     |
|-----------|----------------------------------------|------------|
| Email     | Gmail SMTP with an App Password        | First      |
| Push      | Firebase Cloud Messaging (free)        | Next       |
| SMS       | Pluggable provider, e.g. Twilio        | Later      |
| WhatsApp  | WhatsApp Cloud API                     | Later      |

### Email (first channel)
- Sent from the Worker over SMTP (`smtp.gmail.com:465`) using `worker-mailer`, the same approach as the existing Clinikr Worker.
- Reuses the same Gmail account and App Password as Clinikr, with the From name **Tabby**.
- Settings are Worker vars/secrets: `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `EMAIL_FROM_NAME`, and the secret `SMTP_PASSWORD`.
- Secrets are never committed. Locally they live in `worker/.dev.vars` (git-ignored). In production they are set with `wrangler secret put SMTP_PASSWORD`.
- An `EMAIL_PROVIDER=log` mode prints emails instead of sending them, for local development and tests.

### Notification events
Expense added, edited or deleted; someone settled up with you; you were added to a group; weekly balance reminder (opt-in).
