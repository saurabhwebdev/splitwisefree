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

## Settling up with UPI (free)

Tabby never holds or moves money. It hands the payment to the user's own UPI app, so there is no gateway, no fee and no licence.

- Each person saves their UPI ID in Tabby (Profile). It syncs to the group like any other member detail.
- **Pay with UPI** fires an Android `ACTION_VIEW` intent with a `upi://pay?pa=<payee UPI ID>&pn=<name>&am=<amount>&cu=INR&tn=Tabby: <group>` link. Android shows the chooser, so BHIM, GPay, PhonePe, Paytm or any bank app can pay.
- **Fallback:** show the payee's UPI QR (the same `upi://pay` link encoded as a QR) to scan from any app, or copy the UPI ID.
- **Confirmation:** the intent result (`Status=SUCCESS`, `txnRef`) is treated only as a hint, because apps return it inconsistently. The payer taps "Mark as paid" (optionally adding the UTR), and the payee gets a notification to confirm "Received". The balance updates once it is confirmed.
- **Limits to know:** some UPI apps limit or warn on P2P intent payments, and NPCI rules keep changing. Keep the QR and copy-ID fallbacks visible.
- **Why not a gateway:** a payment gateway collects money for a merchant. It needs KYC as a business, usually charges about 2% and cannot simply move money between friends, so it does not fit a free P2P app.
- **Later, optional:** auto-detect a payment from the bank SMS or UPI app notification, as an opt-in. Google Play restricts SMS access, so this needs a policy check first.
