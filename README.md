# Tabby

Tabby is a free, modern Android app for splitting expenses with friends, roommates and groups. Think Splitwise, without the paywall.

## Goals

- Add shared expenses and split them equally, by exact amounts, by percentage or by shares
- Track who owes whom across groups and one-on-one
- Simplify debts so settling up takes the fewest payments
- Record settlements and keep a clear activity history
- Clean, modern Material You design with dark mode
- Free, with no ads gating core features

## Architecture (planned)

Tabby is local-first. There is no central database to run.

- Each phone keeps all of its data in a local database on the device.
- A tiny Cloudflare Worker on the free tier acts only as a sync relay. It stores per-group change logs so members' phones can catch up, and changes can be end-to-end encrypted so the relay never reads them.
- Groups are joined by invite link or QR code, using anonymous device IDs instead of accounts.

## Status

Working Android app (Kotlin, Jetpack Compose, Room) and a live sync relay (Cloudflare Worker).

- Build: `cd android && ./gradlew assembleDebug` (APK in `app/build/outputs/apk/debug/`).
- Tests: `./gradlew :app:testDebugUnitTest` (app logic) and `cd worker && npx vitest run` (relay).
- Google sign-in is optional: see [docs/GOOGLE_SIGN_IN.md](docs/GOOGLE_SIGN_IN.md).

Privacy note: group data is end-to-end encrypted. To send an email, the phone sends that one message's title and text to the relay, which emails it and keeps nothing.

Not covered by automated tests yet: Room queries, the HTTP relay client and the Compose screens. Those were checked by hand on an emulator.

## License

TBD
