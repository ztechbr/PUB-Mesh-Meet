# Implementation Plan: Offline Mesh Messaging

**Branch**: `001-offline-mesh-messaging` | **Date**: 2026-11-28 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-offline-mesh-messaging/spec.md`

## Summary

MeshTalk is an Android app (Kotlin + Jetpack Compose) that lets nearby people chat with no internet at all. Phones link directly over Bluetooth and Wi-Fi using **Google Nearby Connections** (`P2P_CLUSTER`). On top of those links, MeshTalk runs its own **store-and-forward flooding mesh**: packets carry a 7-hop limit and a 24-hour lifetime, duplicates are removed, inventories are exchanged when a link opens, and signed delivery Acks travel back to the sender. Private messages are end-to-end encrypted with **HPKE (X25519)** and signed with **Ed25519** using Google Tink, so relays can't read them. A single open "Nearby" channel carries signed plaintext. A foreground service keeps the mesh running in the background, on by default. The app declares no `INTERNET` permission, so Android itself prevents it from reaching the internet.

The design is split so that all protocol, crypto and routing logic lives in a **pure-Kotlin `:core` module** and can be tested on the JVM with a simulated many-device mesh.

## Technical Context

**Language/Version**: Kotlin 2.x (JVM target 17)

**Primary Dependencies**: Jetpack Compose (BOM, Material 3), Navigation Compose, Lifecycle/ViewModel, Hilt, Kotlin Coroutines/Flow, `play-services-nearby` (Nearby Connections), Google Tink (`tink-android` / `tink`), kotlinx-serialization-protobuf, Room, DataStore, ZXing core (QR display). Optional for P3: CameraX for QR scanning.

**Storage**: Room (SQLite) for peers, conversations, messages, relay store and seen set. DataStore plus a Tink keyset encrypted by Android Keystore for identity. See [data-model.md](./data-model.md).

**Testing**: JUnit 5 + kotlinx-coroutines-test on `:core`, including a `SimulatedTransport` mesh. JUnit 4 + Turbine for ViewModels. Room instrumented tests. Compose UI tests. A merged-manifest `INTERNET` check. Manual scenarios on devices in [quickstart.md](./quickstart.md).

**Target Platform**: Android 8.0+ (minSdk 26, clarified), targetSdk/compileSdk 35. Phones with Google Play Services.

**Project Type**: mobile-app (Android only, no backend)

**Performance Goals**: discovery within 30 s (SC-002). Direct delivery within 3 s at p95 (SC-003). Delivery within 15 s through 3 relays at p90 (SC-004). Store-and-forward delivery within 30 s of rejoining (SC-005). UI at 60 fps.

**Constraints**: zero internet use (FR-001, SC-006, enforced by the missing permission). Relay storage ≤ 10 MB with oldest dropped first (FR-027). Packets ≤ 8 KiB. Battery ≤ 5%/h in the background (SC-008, met through discovery duty cycling). Relays must not be able to read private content (FR-010, SC-007).

**Scale/Scope**: up to about 50 devices per mesh, up to 7 hops, about 8 screens, text only.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

`.specify/memory/constitution.md` is still the **unfilled template**: it has no ratified principles, MUST rules or quality gates. **There are no constitutional gates to check, so the gate passes trivially (PASS, N/A).**

Without a constitution, this plan follows these working defaults, which are recommended for adoption with `/speckit-constitution`:
1. **Offline-only**: no `INTERNET` permission, no analytics or crash-reporting SDKs.
2. **Test-first for `:core`**: router, crypto and codec tests are written before the code they cover.
3. **Privacy by default**: no plaintext of others' messages at rest, and no telemetry.

**Post-design re-check (after Phase 1)**: PASS. Nothing in the design conflicts with the working defaults above.

## Project Structure

### Documentation (this feature)

```text
specs/001-offline-mesh-messaging/
├── plan.md              # This file
├── research.md          # Phase 0: decisions R1–R10
├── data-model.md        # Phase 1: entities, constraints, state machines
├── quickstart.md        # Phase 1: build and device validation scenarios V1–V15
├── contracts/
│   ├── wire-protocol.md # Phase 1: packet formats and node behaviour (device-to-device contract)
│   └── ui-screens.md    # Phase 1: screens, states, notifications
├── checklists/
│   └── requirements.md
└── tasks.md             # Phase 2 (/speckit-tasks, not created here)
```

### Source Code (repository root)

```text
settings.gradle.kts
build.gradle.kts
gradle/libs.versions.toml               # version catalog

core/                                   # pure Kotlin/JVM, no Android dependencies
├── build.gradle.kts
└── src/
    ├── main/kotlin/app/meshtalk/core/
    │   ├── model/                      # PeerId, MessageId, ShortId, value types
    │   ├── protocol/                   # Frame, Header, bodies, codec (wire-protocol.md)
    │   ├── crypto/                     # IdentityKeys, Signer, HpkeSealer, VerificationCode
    │   ├── routing/                    # MeshRouter, SeenSet, InventorySync, hop/expiry rules
    │   ├── relay/                      # RelayStore interface + cap/eviction policy
    │   └── transport/                  # Transport interface, LinkEvent
    └── test/kotlin/app/meshtalk/core/
        ├── protocol/  crypto/  routing/  relay/
        └── sim/                        # SimulatedTransport, MeshTopology helpers, multi-hop scenarios

app/                                    # Android application
├── build.gradle.kts                    # minSdk 26, verifyNoInternetPermission task
└── src/
    ├── main/
    │   ├── AndroidManifest.xml         # no INTERNET; tools:node="remove" for merged network permissions
    │   └── kotlin/app/meshtalk/
    │       ├── MeshTalkApp.kt  MainActivity.kt
    │       ├── di/                     # Hilt modules
    │       ├── data/
    │       │   ├── db/                 # Room database, entities, DAOs
    │       │   ├── identity/           # Tink keyset + DataStore IdentityRepository
    │       │   └── repo/               # PeerRepository, ConversationRepository, MessageRepository, RoomRelayStore
    │       ├── transport/nearby/       # NearbyTransport : Transport (play-services-nearby)
    │       ├── service/                # MeshService (foreground), BootReceiver, notifications
    │       ├── system/                 # PermissionState, RadioState, PlayServicesState
    │       └── ui/
    │           ├── theme/
    │           ├── navigation/         # NavHost and routes from ui-screens.md
    │           ├── onboarding/  home/  nearby/  chat/  contact/  settings/
    │           └── components/         # StatusBanner, MessageBubble, PeerRow, VerificationCode
    ├── test/                           # ViewModel unit tests
    └── androidTest/                    # Room DAO tests, Compose UI tests
```

**Structure Decision**: two Gradle modules. `:core` holds everything that decides *what* is sent and *whether* it is trusted. It has no Android dependencies, so it is fast to test and the 7-hop, relay-cap and partition scenarios can be simulated with many in-memory nodes. `:app` holds Android-specific parts: Compose UI, Room, Nearby Connections, the foreground service and permissions. The single `Transport` interface between them is the seam that makes the mesh testable without radios.

## Phase Overview (for `/speckit-tasks`)

| Phase | Delivers | Spec |
|---|---|---|
| Setup | Gradle modules, version catalog, the no-INTERNET manifest check, Hilt and Compose skeleton | FR-001, FR-002 |
| Foundation | `:core` codec + crypto + identity, Room schema, `Transport` interface + `SimulatedTransport`, `NearbyTransport`, `MeshService`, permission and radio state | FR-004, FR-026 |
| US1 (P1) | Onboarding, Nearby list, direct chat with Acks, history | FR-003, FR-005–FR-011, FR-021, FR-024 |
| US2 (P2) | Multi-hop flooding, deduplication, hop limit, store-and-forward inventory, expiry/Not delivered/Resend, relay cap | FR-012–FR-016, FR-023, FR-027 |
| US3 (P3) | Shared Nearby channel | FR-017, FR-018 |
| US4 (P3) | Verification code, QR, verified badge, name-collision warning | FR-019, FR-020 |
| Polish | Settings (rename, background switch, delete data), duty cycling, storage-low state, battery measurement, quickstart run | FR-022, FR-025, SC-008 |

## Risks

| Risk | Mitigation |
|---|---|
| Nearby Connections behaves differently across vendors and older versions | Test on at least one phone running Android 8–10. Keep the `Transport` seam so a BLE fallback can be added. |
| Phones without Google Play Services can't use the app | A `PlayServicesMissing` state explains this. A BLE-only transport is listed as future work. |
| No forward secrecy in v1 (R4) | Documented. Revisit with a ratchet once session reliability is known. |
| Recipient ID is visible in the clear (R4) | Documented metadata exposure. Message content stays sealed. |
| Battery budget (SC-008) | Discovery duty cycling while the screen is off. Measured in quickstart V15. |

## Complexity Tracking

No constitution violations to justify.
