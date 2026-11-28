# Quickstart & Validation: Offline Mesh Messaging

**Feature**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md)

## Prerequisites

- JDK 17, Android Studio (latest stable), Android SDK with API 26 and API 35 platforms installed.
- For device tests: **3 Android phones** (at least one on Android 8–10 and one on 13 or newer), each with Google Play Services installed.

## Build and automated checks

```sh
./gradlew :core:test                     # codec, crypto, router, relay cap, simulated multi-hop mesh
./gradlew :app:testDebugUnitTest         # ViewModels
./gradlew :app:verifyNoInternetPermission  # fails if the merged manifest contains INTERNET (SC-006)
./gradlew :app:connectedDebugAndroidTest # Room + Compose UI (needs a device or emulator)
./gradlew :app:assembleDebug
```

Expected: every task passes. `verifyNoInternetPermission` prints `OK: no INTERNET permission`.

## Device setup (each phone)

1. Turn on **airplane mode**, then turn **Bluetooth** and **Wi-Fi** back on. Wi-Fi stays on without joining a network. Turn on Location (needed on Android ≤ 12).
2. `adb install app/build/outputs/apk/debug/app-debug.apk`

## Scenarios

| # | Scenario | Steps | Expected | Covers |
|---|---|---|---|---|
| V1 | First run | Open the app, enter "Ana", grant permissions, keep background relaying on | Home appears in under 2 minutes and the ongoing notification is visible | Story 1 AS1, FR-003, FR-024, SC-001 |
| V2 | Discovery | Phones A and B 2 m apart, both on Nearby | Each sees the other marked **Direct** within 30 s | AS2, FR-007, SC-002 |
| V3 | Direct chat | A sends "hello" to B | It appears on B within 3 s, and A shows **Delivered** | AS3, FR-011, SC-003 |
| V4 | History | Force-stop A, then reopen it | The conversation and messages are still there | AS4, FR-021 |
| V5 | Multi-hop | Place A – B – C with A and C out of range (about 60 m indoors, or different floors). A sends to C | C receives it, A shows **Delivered**, and B's conversations don't include it | Story 2 AS1–2, FR-014, SC-004 |
| V6 | Store-and-forward | B off. A sends to C. Turn B on, walk it to A, then to C | C receives it within 30 s of B arriving | Story 2 AS3, FR-012, SC-005 |
| V7 | Expiry | Debug setting `lifetimeOverride=2m`. Send to an unreachable peer and wait 2 minutes | **Not delivered** appears and Resend works | Story 2 AS4, FR-013 |
| V8 | Shared channel | A posts in Nearby | B and C show it with A's name and the public banner | Story 3, FR-017, FR-018 |
| V9 | Verification | A and B open each other's contact screen | They see the same 12-digit code. After marking it, **Verified** shows | Story 4 AS1, FR-019 |
| V10 | Impersonation | After V9, phone C changes its display name to B's name | A shows a separate, unverified peer and a name-collision warning | Story 4 AS2, FR-020 |
| V11 | Permissions denied | Deny location/nearby permissions | Banner with **Fix**, no crash | FR-026 |
| V12 | Radios off | Turn off Bluetooth | **Radios off** banner with a settings shortcut | Edge case |
| V13 | No internet traffic | Run V1–V8 with a network monitor (for example PCAPdroid, offline mode) filtering on the app's UID | Zero packets from the app | SC-006 |
| V14 | Relay privacy | On B (debug build), export the `relay_item` table after V5 | Only ciphertext, no plaintext "hello" | SC-007 |
| V15 | Battery | Screen off, background on, 3-phone mesh, 1 hour, compare battery % | ≤ 5% drop | SC-008 |

The relay cap (FR-027), the hop limit (FR-015), and deduplication (FR-016) are covered by automated `:core` simulation tests, because they can't be set up reliably by hand.
