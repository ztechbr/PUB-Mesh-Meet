# Research: Offline Mesh Messaging

**Feature**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md) | **Date**: 2026-11-28

Each decision below settles an open question from the plan's Technical Context.

---

## R1. Phone-to-phone transport

- **Decision**: Use the **Google Nearby Connections API** (`play-services-nearby`) with the `P2P_CLUSTER` strategy (any number of connections in any direction). Put it behind a `Transport` interface in `:core` so another transport (for example raw BLE) can be added later without changing routing.
- **Rationale**: Nearby Connections works fully offline. It finds devices over BLE and Bluetooth Classic and moves data over Bluetooth or Wi-Fi Direct/hotspot, switching between them automatically. It supports Android 8.0+, which meets the clarified API 26 minimum. `P2P_CLUSTER` is the only strategy that allows the many-to-many links a mesh needs. Building BLE GATT and Wi-Fi Direct ourselves would mean months of work on device-specific quirks.
- **Alternatives considered**:
  - *Raw BLE GATT + advertising*: no Google Play Services needed, but throughput is very low (about 20–100 kB/s), connection handling differs a lot between vendors, and fragmentation and reassembly would be ours to build. Kept as a future fallback behind `Transport`.
  - *Wi-Fi Direct only*: needs user confirmation dialogs on many devices, handles groups badly, and uses a lot of battery.
  - *Wi-Fi Aware (NAN)*: missing on many low-end phones and needs API 26 plus hardware support. Not universal.
- **Consequences**:
  - Google Play Services must be installed (true on almost all Android phones outside China). It does **not** need internet. Documented in Assumptions.
  - Nearby Connections only reaches **directly linked** peers. Multi-hop delivery is MeshTalk's own routing layer (R3).

## R2. Keeping the app off the internet (FR-001, SC-006)

- **Decision**: The app manifest does **not** declare `android.permission.INTERNET`. Any `INTERNET` or `ACCESS_NETWORK_STATE` permission that libraries merge in is removed with `tools:node="remove"`. A build check fails CI if the merged manifest contains `INTERNET`.
- **Rationale**: Without the `INTERNET` permission, Android blocks the app from opening sockets at the OS level. That is stronger evidence for SC-006 than any code review. Nearby Connections does its work inside the Play Services process, so the app itself never needs `INTERNET`.
- **Alternatives considered**: Removing network calls in code only. Rejected because nothing enforces it and dependencies (analytics, crash reporters) could add calls quietly. No analytics or crash-reporting SDKs are allowed.

## R3. Multi-hop routing (FR-014 to FR-016, FR-012)

- **Decision**: **Store-and-forward flooding with deduplication and a hop limit.**
  - Every packet has a 128-bit random `messageId`, a `hopsRemaining` that starts at 7, and an `expiresAt` set to `createdAt + 24h`.
  - When a node receives a packet, it drops it if the ID is already in its *seen* set. Otherwise it records the ID, hands the packet to the app if this node is the recipient, and, if `hopsRemaining > 0` and the packet is not for this node alone, decrements the counter, stores the packet in the relay store, and forwards it to every directly connected neighbour except the one it came from.
  - **Store-and-forward**: when a new direct link opens, both sides exchange an **inventory** (the IDs of unexpired packets they hold) and each sends the packets the other is missing.
  - **Delivery receipts**: the recipient floods a signed `Ack` packet. When the sender gets it, the message becomes *Delivered*. Any relay that sees it deletes the matching relay item (FR-023).
- **Rationale**: Meshes are small (about 50 nodes) and change constantly. Flooding needs no routing tables, survives churn, and is easy to test. With a 7-hop limit and deduplication, each node handles each message once. Store-and-forward covers FR-012 and SC-005.
- **Alternatives considered**: AODV/DSR on-demand routing (fragile when peers move, complex). Gossip with probabilistic forwarding (less traffic, but delivery is not guaranteed, which risks SC-004). Spray-and-wait DTN (good for very sparse networks, but overkill at this scale).
- **Seen-set**: Message IDs are kept for 25 hours (the 24-hour lifetime plus clock-skew slack) and then pruned.

## R4. Cryptography and identity (FR-004, FR-010, FR-019, FR-020)

- **Decision**: Use **Google Tink** (`tink-android`) on Android and the matching `tink` artifact for JVM tests.
  - **Identity**: an Ed25519 signing key pair plus an X25519 key-agreement key pair, created on first launch. The public **Identity key** is the device's identity, and `peerId = first 16 bytes of SHA-256(signingPublicKey ‖ agreementPublicKey)`.
  - **Short identifier** (FR-006): the first 4 hex characters of `peerId` in upper case, shown as `#A3F9`.
  - **Private messages**: encrypted HPKE-style to the recipient's X25519 key (a fresh ephemeral X25519 key per message → HKDF-SHA256 → AES-256-GCM), with the packet header as associated data. *As built*: this is assembled from Tink's `X25519`, `Hkdf` and JCA AES-GCM primitives rather than Tink's keyset-based HPKE API, because that API does not take raw peer keys easily. It is equivalent to HPKE base mode in structure but is not RFC 9180 byte-compatible. The inner plaintext is signed by the sender with Ed25519, so the recipient can authenticate the sender and relays can neither read nor forge it.
  - **Public packets** (Announce, Channel, Ack): plaintext and signed with Ed25519.
  - **At rest**: private keys sit in a Tink keyset encrypted by an Android Keystore AES-GCM master key (`AndroidKeysetManager`), available from API 23.
  - **Verification code**: SHA-256 of the two identity public keys sorted byte-wise and joined, shown as 12 digits in 3 groups of 4 (`4821 0937 5512`). It reads the same on both phones. A QR code of the same value is shown for scanning.
  - **Key change** (FR-020): a peer is identified by `peerId`, which is derived from its keys. A known display name appearing with a different `peerId` shows up as a separate peer (Story 4, scenario 2). If a *verified* contact's name is reused by a new key, the UI warns the user.
- **Rationale**: Tink provides X25519 and Ed25519 in pure Java, so they work on API 26 where the platform JCA lacks X25519 (added in API 33). It is maintained by Google, misuse-resistant, and HPKE is a standard (RFC 9180).
- **Alternatives considered**: libsodium via Lazysodium (needs native libraries and adds about 1 MB per ABI). Signal Protocol (forward secrecy, but its double ratchet needs reliable two-way sessions, which a store-and-forward mesh can't guarantee; deferred). Platform JCA ECDH on P-256 (works on API 26, but more ways to get it wrong).
- **Known limitation**: no forward secrecy in v1. If a device's long-term key is stolen, messages it captured earlier can be decrypted. Recorded in the plan's risks.
- **Metadata**: the recipient's `peerId` travels in the clear, because relays need it to route and to delete items on Ack. That is acceptable for v1 and documented.

## R5. Wire encoding

- **Decision**: Use **kotlinx-serialization-protobuf** for every packet, with an outer `Frame { version, type, body }`.
- **Rationale**: Compact binary, no code generation step, and the same library runs in the pure-JVM `:core` module. Having a version field allows protocol changes later.
- **Alternatives considered**: JSON (2–3× larger, which matters over BLE). Protobuf with protoc codegen (an extra build step for no gain at this size). CBOR (fine, but proto field numbering makes compatibility easier to reason about).
- **Limits**: message text is at most 1,000 characters (≤ 4,000 bytes in UTF-8). A full packet is at most 8 KiB, well under the Nearby Connections BYTES payload limit (about 32 KiB), so no fragmentation is needed.

## R6. Local storage (FR-021 to FR-023, FR-027)

- **Decision**: Use **Room** (SQLite) with separate tables for peers, conversations, messages, the relay store, and the seen set. The relay store tracks `sizeBytes` for each row. A store transaction keeps total relay storage at or below 10 MB (10,485,760 bytes) by deleting the oldest `receivedAt` rows first. The user's own messages are in the `message` table and do not count toward the limit.
- **Rationale**: Room is the standard on Android, supports Flow for reactive Compose UI, and handles migrations.
- **Alternatives considered**: DataStore (not relational) and SQLDelight (fine, but Room is the more common choice in Compose projects). Encrypting the database with SQLCipher was deferred: Android file-based encryption already protects data at rest on API 26+ devices that have a lock screen, and relayed content is already end-to-end encrypted.

## R7. Background operation and battery (FR-024, FR-025, SC-008)

- **Decision**: Use a **foreground service** (`MeshService`) that owns the transport and routing, with an ongoing notification titled "MeshTalk is relaying messages" that has a **Stop** action. It is on by default after onboarding (clarified), declared with `foregroundServiceType="connectedDevice"` for API 34+, and starts again after reboot only if the user left it on.
  - **Duty cycling**: discovery and advertising run all the time while the app is in the foreground. *As built*: whenever the app is not visible (tracked with `ProcessLifecycleOwner`, which covers screen-off), the service advertises all the time but discovers for 20 seconds out of every 60. Existing connections stay up in both cases.
- **Rationale**: Android kills ordinary background work (Doze, background-execution limits from API 26), so only a foreground service can keep links alive. Duty cycling discovery is the biggest battery saving available and targets the 5%-per-hour budget in SC-008.
- **Alternatives considered**: WorkManager periodic jobs (15-minute minimum interval, which can't keep links up). Running only in the foreground (contradicts the clarified default-on choice).

## R8. Android permissions (FR-026)

- **Decision**: Request permissions by API level, each with an explanation screen first:
  - API 26–30: `ACCESS_FINE_LOCATION`, plus `BLUETOOTH`, `BLUETOOTH_ADMIN`, `ACCESS_WIFI_STATE` and `CHANGE_WIFI_STATE` (granted at install).
  - API 31–32: `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, and `ACCESS_FINE_LOCATION`, which Nearby still needs for Wi-Fi.
  - API 33+: the above plus `NEARBY_WIFI_DEVICES` and `POST_NOTIFICATIONS`.
  - API 34+: `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_CONNECTED_DEVICE`.
  - The app also checks that Bluetooth and location services are on, and shows the "Radios off" state with a shortcut to settings.
- **Rationale**: These are the permission sets Nearby Connections documents for each API level.

## R9. UI stack

- **Decision**: Kotlin 2.x, **Jetpack Compose** with Material 3 (the user's requirement), Navigation Compose, a single activity, MVVM with `ViewModel` + `StateFlow`, Hilt for dependency injection, and Coroutines/Flow throughout. QR codes are generated with ZXing `core`, which runs offline and in pure Java. QR **scanning** uses CameraX + ZXing and is an optional P3 task.
- **Rationale**: This is the standard modern Android stack, and every part of it runs offline.

## R10. Testing strategy

- **Decision**:
  - **`:core` (pure JVM)**: JUnit 5 + kotlinx-coroutines-test tests for the codec, crypto, router, deduplication, hop limit, store-and-forward, and relay cap. A **`SimulatedTransport`** links many in-memory nodes into any topology (line, star, partition and rejoin), so multi-hop scenarios from Stories 2 and 3 run as fast, deterministic unit tests.
  - **`:app`**: Room DAO tests (instrumented), ViewModel tests with Turbine, Compose UI tests for onboarding, nearby, chat, and permission states, and a merged-manifest check that `INTERNET` is absent.
  - **Manual and device tests**: the [quickstart.md](./quickstart.md) scenarios on 2–3 physical phones in airplane mode, plus a battery measurement for SC-008.
- **Rationale**: Nearby Connections can't run in emulators or CI, so keeping it behind `Transport` lets almost all logic be tested without radios.
