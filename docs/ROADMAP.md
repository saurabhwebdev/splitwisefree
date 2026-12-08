# Tabby roadmap

## Phase 0: Decide (now)
- Tech stack for the Android app (recommended: Kotlin + Jetpack Compose with Room).
- Architecture and notification design: see [ARCHITECTURE.md](ARCHITECTURE.md).

## Phase 1: Design everything before building
- Brand: name, logo, app icon (adaptive and monochrome), color palette, typography.
- Splash screen and onboarding.
- Every screen in light and dark mode: home and balances, groups list, group detail, add or edit expense (all split modes), settle up, activity, friend detail, invite by link or QR, join group, notification settings, profile and settings, empty and error states.
- A clickable prototype to review before any code is written.

## Phase 2: Build
- App shell, theme, navigation, local database.
- Groups, expenses, splits, balances, debt simplification, settle up.
- Cloudflare Worker: sync relay and notification dispatcher with email.
- Sync engine with end-to-end encryption.

## Phase 3: More channels and polish
- Firebase push, then SMS and WhatsApp.
- Currency support, receipts, export, widgets.
