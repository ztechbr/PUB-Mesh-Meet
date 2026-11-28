---

description: "Task list for Offline Mesh Messaging (MeshTalk)"
---

# Tasks: Offline Mesh Messaging

**Input**: Design documents from `/specs/001-offline-mesh-messaging/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/wire-protocol.md, contracts/ui-screens.md, quickstart.md

**Tests**: Included for `:core` (the plan's working default is test-first for protocol, crypto and routing, R10) and for the app's no-INTERNET guarantee (SC-006). Within each story, test tasks come before the code they cover and must fail first.

**Organization**: Tasks are grouped by user story so each story can be built and tested on its own.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on unfinished tasks)
- **[Story]**: US1–US4 map to the user stories in spec.md

## Path Conventions

- `core/src/main/kotlin/app/meshtalk/core/`: pure-Kotlin protocol, crypto, routing (abbreviated **`core/…`** below)
- `core/src/test/kotlin/app/meshtalk/core/`: JVM tests (**`core-test/…`**)
- `app/src/main/kotlin/app/meshtalk/`: Android app (**`app/…`**)
- `app/src/test/…` and `app/src/androidTest/…`: app tests

The abbreviations are for reading only. Every file is created at its full path.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Gradle project, modules, and the offline guarantee from day one.

- [X] T001 Create the Gradle wrapper, root `settings.gradle.kts` (modules `:core`, `:app`), and root `build.gradle.kts` per plan.md Project Structure
- [X] T002 Create the version catalog `gradle/libs.versions.toml` with current stable versions of AGP, Kotlin 2.x, the Compose BOM, Material 3, Navigation Compose, Lifecycle, Hilt, Coroutines, kotlinx-serialization-protobuf, Room, DataStore, Tink (`tink`, `tink-android`), `play-services-nearby`, ZXing core, JUnit 5, Turbine (research.md R1, R4–R6, R9, R10)
- [X] T003 [P] Configure the `:core` pure Kotlin/JVM module (JVM 17, kotlinx-serialization plugin, JUnit 5) in `core/build.gradle.kts`
- [X] T004 [P] Configure the `:app` Android module (minSdk 26, target/compileSdk 35, Compose, Hilt, KSP for Room, depends on `:core`) in `app/build.gradle.kts`
- [X] T005 Create `app/src/main/AndroidManifest.xml` with the API-level permission set from research.md R8, the `MeshService` declaration with `foregroundServiceType="connectedDevice"`, and `<uses-permission android:name="android.permission.INTERNET" tools:node="remove"/>` plus the same for `ACCESS_NETWORK_STATE` (FR-001, FR-002, R2)
- [X] T006 Add the Gradle task `verifyNoInternetPermission` in `app/build.gradle.kts`. It reads the merged debug and release manifests, fails if `android.permission.INTERNET` is present, prints `OK: no INTERNET permission`, and is wired into `check` (SC-006, quickstart.md)
- [X] T007 [P] Create `app/…/MeshTalkApp.kt` (`@HiltAndroidApp`) and `app/…/MainActivity.kt` (a single activity with an empty Compose `setContent`), plus `app/…/ui/theme/` (Material 3 light and dark theme)
- [X] T008 [P] Add `.gitignore` (Android/Kotlin/Gradle: `build/`, `.gradle/`, `local.properties`, `.idea/`, `*.iml`, `.DS_Store`, `captures/`, `*.apk`, `*.aab`)

**Checkpoint**: `./gradlew :core:test :app:assembleDebug :app:verifyNoInternetPermission` succeeds on an empty app.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Value types, wire codec, crypto, the transport seam, persistence and the mesh service. Every story needs these.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete.

### Tests (write first, must fail)

- [X] T009 [P] Codec round-trip and limit tests (every frame type, frames over 8 KiB rejected, unknown version dropped, unknown fields ignored) in `core-test/protocol/FrameCodecTest.kt` per contracts/wire-protocol.md
- [X] T010 [P] Crypto tests (Ed25519 sign/verify, HPKE seal/open with header AAD, tampered ciphertext rejected, `derivePeerId` deterministic, `ShortId` is 4 upper-case hex characters, verification code identical for both orderings) in `core-test/crypto/CryptoTest.kt` per research.md R4
- [X] T011 [P] `SimulatedTransport` tests (links, disconnects, delivery between linked nodes only) in `core-test/sim/SimulatedTransportTest.kt`

### Core implementation

- [X] T012 [P] Create the value types `PeerId` (16 bytes, hex), `MessageId` (16 random bytes), `ShortId`, `DisplayName` (validates data-model.md `LocalIdentity.displayName` / `Peer.displayName`), and `MessageText` (validates data-model.md `Message.text`) in `core/…/model/`
- [X] T013 Create `Frame`, `Header`, `AnnounceBody`, `DirectBody`, `InnerDirect`, `ChannelBody`, `AckBody`, `InventoryBody` and `RequestBody` as `@Serializable` protobuf classes with stable field numbers, plus `FrameCodec` (encode/decode, 8,192-byte limit, version check) in `core/…/protocol/` per contracts/wire-protocol.md
- [X] T014 [P] Implement `IdentityKeys` (Ed25519 + X25519 generation, `derivePeerId`), `Signer`, `HpkeSealer` (DHKEM_X25519_HKDF_SHA256/AES_256_GCM, AAD = header without hops), and `VerificationCode` (12 digits, 3×4) in `core/…/crypto/` using Tink per research.md R4 (FR-010). The derivation covers data-model.md `LocalIdentity.peerId`, `LocalIdentity.signingPublicKey` and `LocalIdentity.agreementPublicKey`
- [X] T015 [P] Define the `Transport` interface (`start`, `stop`, `send(linkId, bytes)`, `events: Flow<LinkEvent>` with `Connected`, `Disconnected`, `Received`) in `core/…/transport/Transport.kt`
- [X] T016 Implement `SimulatedTransport` and `MeshTopology` (line, star, partition/rejoin helpers) for tests in `core-test/sim/`
- [X] T017 [P] Define the storage interfaces `RelayStore`, `SeenStore`, `PeerDirectory`, `MessageSink` and `Clock` that `MeshRouter` depends on, in `core/…/relay/` and `core/…/routing/`

### App persistence and identity

- [X] T018 Create Room entities and `MeshTalkDatabase` in `app/…/data/db/` with columns and constraints per data-model.md:
  - `PeerEntity`: `Peer.peerId`, `Peer.signingPublicKey`, `Peer.agreementPublicKey`, `Peer.displayName`, `Peer.lastSeenAt`, `Peer.hopDistance`, `Peer.verified`, `Peer.verifiedAt`
  - `ConversationEntity`: `Conversation.id`, `Conversation.kind`, `Conversation.peerId`, `Conversation.lastMessageAt`, `Conversation.unreadCount`. Seed exactly one `channel:nearby` row on creation.
  - `MessageEntity`: `Message.messageId`, `Message.conversationId`, `Message.senderPeerId`, `Message.direction`, `Message.text`, `Message.createdAt`, `Message.expiresAt`, `Message.status`, `Message.deliveredAt`. Deleting a conversation cascades to its messages.
  - `RelayItemEntity`: `RelayItem.messageId`, `RelayItem.packetType`, `RelayItem.recipientPeerId`, `RelayItem.frameBytes`, `RelayItem.sizeBytes`, `RelayItem.hopsRemaining`, `RelayItem.expiresAt`, `RelayItem.receivedAt`
  - `SeenPacketEntity`: `SeenPacket.messageId`, `SeenPacket.seenAt`
- [X] T019 Create the DAOs `PeerDao`, `ConversationDao`, `MessageDao`, `RelayItemDao` and `SeenPacketDao` (Flow queries for the UI, plus `sumSizeBytes`, `deleteOldestUntil`, `deleteExpired` and `pruneSeenBefore`) in `app/…/data/db/`
- [X] T020 Implement `IdentityRepository` in `app/…/data/identity/`. It keeps the Tink keyset in an `AndroidKeysetManager` with a Keystore master key, and stores data-model.md `LocalIdentity.displayName`, `LocalIdentity.backgroundRelayEnabled` (default true) and `LocalIdentity.onboardingCompleted` (default false) in DataStore. It creates the identity on first launch (FR-004)
- [X] T021 [P] Implement `RoomSeenStore : SeenStore` and the `PeerDirectory` adapter (implemented by `PeerRepository`) in `app/…/data/repo/`. `RoomRelayStore` moved to T047, where the relay cap is built
- [X] T022 [P] Create Hilt modules (database, identity, transport, router, `Clock`) in `app/…/di/`

### Transport, service, system state

- [X] T023 Implement `NearbyTransport : Transport` with Nearby Connections `P2P_CLUSTER`: advertise and discover with service ID `app.meshtalk.v1`, accept connections automatically, BYTES payloads, and stable `linkId` per endpoint, in `app/…/transport/nearby/NearbyTransport.kt` (R1)
- [X] T024 Implement the `MeshService` foreground service in `app/…/service/MeshService.kt`. It owns the `Transport` and `MeshRouter` lifecycle and shows the ongoing notification "MeshTalk is relaying messages" with a **Stop** action, and the `connectedDevice` type on API 34+ (FR-024, R7). Add `app/…/service/Notifications.kt` (channels for "Relaying" and "Messages")
- [X] T025 [P] Implement `PermissionState`, `RadioState` (Bluetooth and location on/off) and `PlayServicesState` as `StateFlow`s in `app/…/system/`, including the per-API permission lists from research.md R8
- [X] T026 [P] Implement the `StatusBanner` composable covering `PermissionsMissing`, `RadiosOff`, `PlayServicesMissing` and `StorageLow`, with the actions from contracts/ui-screens.md, in `app/…/ui/components/StatusBanner.kt` (FR-026)
- [X] T027 Create `MeshTalkNavHost` with every route from contracts/ui-screens.md (placeholder screens for now) in `app/…/ui/navigation/`

**Checkpoint**: T009–T011 pass. The app starts, the service runs and shows its notification, and two phones log `Connected` link events.

---

## Phase 3: User Story 1 - Chat directly with a nearby person (Priority: P1) 🎯 MVP

**Goal**: Without an account, set a name, see people in direct range, exchange private messages with Delivered status, and keep the history.

**Independent Test**: quickstart.md V1–V4, with 2 phones in airplane mode.

### Tests for User Story 1 ⚠️ (write first, must fail)

- [X] T028 [P] [US1] Router test: two directly linked nodes. An ANNOUNCE makes each a direct peer (`hopDistance == 1`). A DIRECT from A reaches B's `MessageSink` decrypted, B emits an ACK, and A's message becomes DELIVERED. A forged signature is dropped. File: `core-test/routing/DirectMessagingTest.kt`
- [X] T029 [P] [US1] ViewModel tests with Turbine for `OnboardingViewModel` (name validation per data-model.md `LocalIdentity.displayName`) and `ChatViewModel` (send is blocked for empty text or text over 1,000 characters per data-model.md `Message.text`, status updates) in `app/src/test/kotlin/app/meshtalk/ui/`

### Implementation for User Story 1

- [X] T030 [US1] Implement `MeshRouter` (receive steps 1–4 from contracts/wire-protocol.md: decode, expiry check, seen set, signature check, deliver to `MessageSink`, create ACK) and ANNOUNCE broadcasting every 60 s and on each `Connected` link, in `core/…/routing/MeshRouter.kt`. Direct-only for now: no forwarding
- [X] T031 [US1] Implement `MeshRouter.sendDirect(recipient, text)`. It builds a header (`hopsRemaining = 7`, `expiresAt = createdAt + 24h` per data-model.md `Message.expiresAt`), seals the payload with HPKE, signs `InnerDirect`, and sends to linked neighbours. File: `core/…/routing/MeshRouter.kt`
- [X] T032 [US1] Implement `PeerRepository` in `app/…/data/repo/PeerRepository.kt`. It upserts on valid ANNOUNCE (`peerId` must match the keys per data-model.md `Peer.peerId`), updates data-model.md `Peer.lastSeenAt` and `Peer.hopDistance`, and exposes reachability (Direct/Relayed/Unreachable, 90 s window) as a Flow (FR-007, FR-008)
- [X] T033 [US1] Implement `MessageRepository` / `RoomMessageSink` in `app/…/data/repo/`. It saves outgoing messages as SENDING and incoming ones as RECEIVED, applies ACK → DELIVERED with `deliveredAt` (data-model.md `Message.status`, `Message.deliveredAt`), creates the `dm:<peerId>` conversation on demand, and updates data-model.md `Conversation.lastMessageAt` and `Conversation.unreadCount` (FR-011, FR-021)
- [X] T034 [US1] Wire `MeshRouter` + `NearbyTransport` + repositories in `MeshService` (start on onboarding completion and app launch) in `app/…/service/MeshService.kt`
- [X] T035 [P] [US1] Build the `onboarding/name` screen + `OnboardingViewModel` (1–32 character validation, short-ID preview) in `app/…/ui/onboarding/` (FR-003, FR-006)
- [X] T036 [P] [US1] Build the `onboarding/permissions` screen (explanation before each system dialog, then request; Not now leads to the `PermissionsMissing` banner) in `app/…/ui/onboarding/PermissionsScreen.kt` (FR-026)
- [X] T037 [P] [US1] Build the `onboarding/background` screen (on by default, explains the notification, Turn off option) that writes data-model.md `LocalIdentity.backgroundRelayEnabled` and sets `LocalIdentity.onboardingCompleted`, in `app/…/ui/onboarding/BackgroundScreen.kt` (FR-024, FR-025)
- [X] T038 [P] [US1] Build the `nearby` screen + `NearbyViewModel` (`PeerRow` with name, `#ABCD`, a Direct/Relayed/Unreachable badge, the empty state "Searching for people nearby…") in `app/…/ui/nearby/` and `app/…/ui/components/PeerRow.kt`
- [X] T039 [P] [US1] Build the `home` screen + `HomeViewModel` (pinned Nearby channel row, private conversations by last message, unread badges, `StatusBanner`) in `app/…/ui/home/`
- [X] T040 [US1] Build the `chat/{conversationId}` screen + `ChatViewModel` (`MessageBubble` with a Sending/Delivered indicator, composer with a counter shown from 900 characters and send blocked above 1,000, marks messages read) in `app/…/ui/chat/` and `app/…/ui/components/MessageBubble.kt` (FR-009, FR-011)
- [X] T041 [US1] Post a new-private-message notification (sender name + preview, deep link to `chat/dm:{peerId}`) from `RoomMessageSink`, in `app/…/service/Notifications.kt` (FR-024)
- [X] T042 [US1] Compose UI tests for onboarding (Continue disabled while the name is invalid), the nearby empty state, and the chat counter and send block, in `app/src/androidTest/kotlin/app/meshtalk/ui/Us1UiTest.kt`

**Checkpoint**: US1 is fully usable on 2 phones. Run quickstart.md V1–V4.

---

## Phase 4: User Story 2 - Reach people beyond direct range (Priority: P2)

**Goal**: Multi-hop relaying, store-and-forward, 24-hour expiry with Not delivered and Resend, and the 10 MB relay cap.

**Independent Test**: quickstart.md V5–V7 on 3 phones, plus the `:core` simulation tests.

### Tests for User Story 2 ⚠️ (write first, must fail)

- [X] T043 [P] [US2] Simulation: line A–B–C. A → C is delivered, the ACK reaches A, B's `MessageSink` gets nothing, and B's relay store holds only ciphertext (FR-010, SC-007). File: `core-test/sim/MultiHopTest.kt`
- [X] T044 [P] [US2] Simulation: a line of 9 nodes. A packet travels at most 7 relays (FR-015). In a ring topology each node handles each packet only once (FR-016). File: `core-test/sim/HopLimitAndDedupTest.kt`
- [X] T045 [P] [US2] Simulation: partition and rejoin. A sends while C is unreachable, B carries the message, and C gets it after the inventory exchange. With a fake clock past 24 h, the message expires and A's status becomes NOT_DELIVERED (FR-012). File: `core-test/sim/StoreAndForwardTest.kt`
- [X] T046 [P] [US2] Relay store test: inserts over 10,485,760 bytes evict the oldest `receivedAt` first, items addressed to this node are never stored, and an ACK deletes the matching DIRECT item (FR-023, FR-027). File: `core-test/relay/RelayPolicyTest.kt`

### Implementation for User Story 2

- [X] T047 [US2] Implement the `RelayPolicy` cap and eviction (≤ 10,485,760 bytes total, drop oldest first) and expiry checks against data-model.md `RelayItem.sizeBytes`, `RelayItem.receivedAt`, `RelayItem.expiresAt` and `RelayItem.frameBytes` (8 KiB maximum), in `core/…/relay/RelayPolicy.kt`. Mirror it in `RoomRelayStore` as one transaction (FR-027)
- [X] T048 [US2] Extend `MeshRouter` with forwarding (receive step 5: decrement data-model.md `RelayItem.hopsRemaining`, store a `RelayItem` with data-model.md `RelayItem.packetType` and `RelayItem.recipientPeerId`, forward to every neighbour except the source, never forward at 0, never store ANNOUNCE) and ACK-triggered relay deletion, in `core/…/routing/MeshRouter.kt` (FR-014–FR-016, FR-023)
- [X] T049 [US2] Implement `InventorySync` (on `Connected`, send INVENTORY of unexpired relay items + own unacked outgoing messages, answer REQUEST with the stored frames, request what is missing) in `core/…/routing/InventorySync.kt` (FR-012, SC-005)
- [X] T050 [US2] Implement the seen-set prune (data-model.md `SeenPacket.seenAt` older than 25 h) and the 5-minute expiry sweep (relay items past `RelayItem.expiresAt`, own messages past data-model.md `Message.expiresAt` without an ACK become `NOT_DELIVERED`) in `core/…/routing/Maintenance.kt`, scheduled from `MeshService`
- [X] T051 [US2] Record multi-hop distance from ANNOUNCE (`7 - hopsRemaining + 1`) into data-model.md `Peer.hopDistance` and show the **Relayed** badge, in `app/…/data/repo/PeerRepository.kt`
- [X] T052 [US2] Add the Not delivered indicator and a **Resend** action (a new `messageId`, the old message stays NOT_DELIVERED) in `app/…/ui/chat/ChatViewModel.kt` and `app/…/ui/components/MessageBubble.kt` (FR-013)
- [X] T053 [US2] Add a debug-only `lifetimeOverride` setting (used by quickstart V7) in `app/src/debug/kotlin/app/meshtalk/debug/DebugSettings.kt`

**Checkpoint**: T043–T046 pass. Run quickstart.md V5–V7 on 3 phones.

---

## Phase 5: User Story 3 - Shared Nearby channel (Priority: P3)

**Goal**: One open channel that reaches everyone in the mesh, clearly marked as public.

**Independent Test**: quickstart.md V8.

### Tests for User Story 3 ⚠️

- [X] T054 [P] [US3] Simulation: star and line topologies. One CHANNEL post reaches every node once. A node that joins later receives it through the inventory while it is unexpired (Story 3 AS2). File: `core-test/sim/ChannelTest.kt`

### Implementation for User Story 3

- [X] T055 [US3] Implement `MeshRouter.sendChannel(text)` and CHANNEL receive (signature check against the known Announce keys, otherwise flag as "unverified sender"), relayed like other packets, in `core/…/routing/MeshRouter.kt` (FR-017)
- [X] T056 [US3] Store channel messages in the `channel:nearby` conversation (data-model.md `Conversation.kind` = CHANNEL), with outgoing SENDING → DELIVERED once sent to at least one neighbour, in `app/…/data/repo/MessageRepository.kt`
- [X] T057 [US3] Show the sender's name on each channel message and a public banner ("Anyone nearby can read messages here") in the chat screen when it is the channel, in `app/…/ui/chat/` (FR-018)

**Checkpoint**: Run quickstart.md V8.

---

## Phase 6: User Story 4 - Verify who you are talking to (Priority: P3)

**Goal**: Matching verification codes, a Verified badge, and a warning when a verified name is reused by another identity.

**Independent Test**: quickstart.md V9–V10.

### Tests for User Story 4 ⚠️

- [X] T058 [P] [US4] Test that a new `peerId` announcing a verified peer's `displayName` creates a separate unverified peer and raises a `NameCollisionWarning`, in `app/src/test/kotlin/app/meshtalk/data/PeerRepositoryCollisionTest.kt` (FR-020)

### Implementation for User Story 4

- [X] T059 [US4] Add `markVerified(peerId)` (sets data-model.md `Peer.verified` and `Peer.verifiedAt`) and name-collision detection to `PeerRepository`, in `app/…/data/repo/PeerRepository.kt` (FR-019, FR-020)
- [X] T060 [US4] Build the `contact/{peerId}` screen + `ContactViewModel` (name, short ID, 12-digit `VerificationCode`, QR code from ZXing core, a Mark verified button, collision warning, Delete conversation) in `app/…/ui/contact/` and `app/…/ui/components/VerificationCode.kt`
- [X] T061 [P] [US4] Show the Verified badge in `PeerRow` and in the chat top bar, and the collision warning on home/chat, in `app/…/ui/components/PeerRow.kt` and `app/…/ui/chat/`
- [ ] T062 [P] [US4] (Optional, not started: the QR code is shown but scanning is not built) QR scanning with CameraX + ZXing that matches a scanned code and marks the contact verified, in `app/…/ui/contact/ScanCodeScreen.kt` (camera permission requested only here)

**Checkpoint**: Run quickstart.md V9–V10.

---

## Phase 7: Polish & Cross-Cutting Concerns

- [X] T063 Build the `settings` screen + `SettingsViewModel` (rename per data-model.md `LocalIdentity.displayName` while keeping the identity, a background relaying switch per `LocalIdentity.backgroundRelayEnabled` that starts and stops `MeshService`, relay storage used as "X MB of 10") in `app/…/ui/settings/` (FR-005, FR-025, FR-027)
- [X] T064 Implement **Delete all data** (confirmation dialog, clear Room + DataStore + delete the Tink keyset, stop the service, restart onboarding) in `app/…/ui/settings/` and `app/…/data/identity/IdentityRepository.kt` (FR-022)
- [X] T065 [P] Implement the stop action on the ongoing notification (turns `backgroundRelayEnabled` off) and `BootReceiver` (restarts only if on) in `app/…/service/` (FR-025)
- [X] T066 [P] Discovery duty cycling: discovery runs continuously in the foreground and 20 s of every 60 s with the screen off, and advertising always runs, in `app/…/transport/nearby/NearbyTransport.kt` and `MeshService` (SC-008, R7)
- [X] T067 [P] `StorageLow` detection (under 50 MB free) feeding `StatusBanner` in `app/…/system/StorageState.kt`
- [X] T068 [P] Room DAO instrumented tests (cascade delete, relay cap query, expiry) in `app/src/androidTest/kotlin/app/meshtalk/data/DaoTest.kt`
- [ ] T069 [P] (Not started; content descriptions exist on icons) Extract every user-facing string into `app/src/main/res/values/strings.xml`, ready for translation (Assumptions: language), and add content descriptions for accessibility
- [ ] T070 (Needs 2–3 physical phones; emulators cannot run Nearby Connections) Run `./gradlew check` (including `verifyNoInternetPermission`) and every quickstart.md scenario V1–V15 on physical devices in airplane mode (FR-002), then record results and battery numbers in `specs/001-offline-mesh-messaging/quickstart.md`

---

## Dependencies & Execution Order

### Phase dependencies

- **Setup (Phase 1)** has no dependencies.
- **Foundational (Phase 2)** depends on Setup and **blocks every story**.
- **US1 (Phase 3)** depends on Foundational. It is the MVP.
- **US2 (Phase 4)** depends on Foundational and extends US1's `MeshRouter` (T030/T031) and the chat UI (T040). Do it after US1.
- **US3 (Phase 5)** depends on Foundational. It uses US2 forwarding to reach beyond direct range, but works for direct neighbours with only US1 in place.
- **US4 (Phase 6)** depends on Foundational and US1's `PeerRepository` (T032). It is independent of US2 and US3.
- **Polish (Phase 7)** comes after the stories you plan to ship.

```
Setup ─▶ Foundational ─▶ US1 ─┬─▶ US2 ─▶ US3
                              └─▶ US4
                                       └─▶ Polish
```

### Within each story

Tests (they must fail) → `:core` routing → app repositories → UI → story checkpoint.

## Parallel Examples

**Foundational**: T009, T010, T011 together. Then T012, T014, T015, T017 together. T021, T022, T025, T026 together after T018–T020.

**US1**: T028 and T029 together. After T030–T034, the screens T035–T039 run in parallel (different files).

**US2**: T043, T044, T045, T046 together. Then T047 → T048 → T049 → T050 one after another (they share `MeshRouter`), and T051–T053 in parallel.

**US4**: T061 and T062 alongside T060.

## Implementation Strategy

1. **MVP**: Phases 1–3 (US1). Two phones chatting offline. Stop and validate with quickstart V1–V4.
2. **Mesh**: add US2. This turns direct chat into a real multi-hop mesh. Validate V5–V7.
3. **Group and trust**: US3 and US4 in either order. US4 can start right after US1.
4. **Polish**: settings, delete data, battery duty cycling, then the full V1–V15 run.
