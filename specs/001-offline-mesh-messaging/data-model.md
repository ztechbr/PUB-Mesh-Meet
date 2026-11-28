# Data Model: Offline Mesh Messaging

**Feature**: [spec.md](./spec.md) | **Research**: [research.md](./research.md) | **Date**: 2026-11-28

All data stays on the device (FR-021). Everything except `LocalIdentity` lives in a Room database; `LocalIdentity` lives in an encrypted Tink keyset plus DataStore. Wire packet formats are in [contracts/wire-protocol.md](./contracts/wire-protocol.md).

## LocalIdentity (spec entity: "Identity (Me)")

Stored in DataStore, with the private keys in a Tink keyset protected by Android Keystore (R4).

| Field | Type | Constraints |
|---|---|---|
| `LocalIdentity.peerId` | 16 bytes (32 hex) | Required. Derived: first 16 bytes of SHA-256(signingPub ‖ agreementPub). Never changes until the user deletes all data (FR-004, FR-022). |
| `LocalIdentity.signingPublicKey` | 32 bytes | Required. Ed25519. |
| `LocalIdentity.agreementPublicKey` | 32 bytes | Required. X25519. |
| `LocalIdentity.displayName` | String | Required. 1–32 characters after trimming. No control characters. Changeable at any time (FR-003, FR-005). |
| `LocalIdentity.backgroundRelayEnabled` | Boolean | Required. Default `true` (FR-024, clarified). |
| `LocalIdentity.onboardingCompleted` | Boolean | Required. Default `false`. |

Derived value: `shortId` = the first 4 hex characters of `peerId`, upper case (FR-006).

## Peer

Table `peer`. One row per remote identity ever seen.

| Field | Type | Constraints |
|---|---|---|
| `Peer.peerId` | String (32 hex) | Primary key. Must equal the value derived from the two public keys, otherwise the Announce is rejected. |
| `Peer.signingPublicKey` | ByteArray(32) | Required. |
| `Peer.agreementPublicKey` | ByteArray(32) | Required. |
| `Peer.displayName` | String | Required. 1–32 characters. The value from the most recent valid Announce. |
| `Peer.lastSeenAt` | Instant (epoch ms) | Required. |
| `Peer.hopDistance` | Int? | Null means unreachable. 1 means a direct link. 2–8 means through relays (up to 7 relaying devices, FR-015). |
| `Peer.verified` | Boolean | Required. Default `false` (FR-019). |
| `Peer.verifiedAt` | Instant? | Set when `verified` becomes true. |

**Reachability state** (shown in the UI, FR-007, FR-008):

```
Direct    hopDistance == 1  && lastSeenAt within 90 s
Relayed   hopDistance 2..8  && lastSeenAt within 90 s
Unreachable  otherwise
```

**Name collision** (FR-020, Story 4): if a new `peerId` announces the same `displayName` as a **verified** peer, a `NameCollisionWarning` is raised in the UI. The new peer still gets its own row and starts unverified.

## Conversation

Table `conversation`.

| Field | Type | Constraints |
|---|---|---|
| `Conversation.id` | String | Primary key. `"dm:<peerId>"` for private conversations, `"channel:nearby"` for the single shared channel. |
| `Conversation.kind` | Enum `DIRECT`, `CHANNEL` | Required. Exactly one `CHANNEL` row exists (clarified: one open channel). |
| `Conversation.peerId` | String? | Required when `kind = DIRECT`, null when `CHANNEL`. Foreign key to `Peer.peerId`. |
| `Conversation.lastMessageAt` | Instant? | Used for sorting. |
| `Conversation.unreadCount` | Int | ≥ 0. |

Deleting a conversation also deletes its messages (FR-022).

## Message (the user's own conversation history)

Table `message`. Holds only messages this user sent or received. **Does not** count toward the relay cap (FR-027).

| Field | Type | Constraints |
|---|---|---|
| `Message.messageId` | String (32 hex) | Primary key. 128-bit random value, also used for deduplication (FR-016). |
| `Message.conversationId` | String | Required. Foreign key to `Conversation.id`. |
| `Message.senderPeerId` | String | Required. Local `peerId` for outgoing messages. |
| `Message.direction` | Enum `OUTGOING`, `INCOMING` | Required. |
| `Message.text` | String | Required. 1–1,000 characters after trimming (FR-009). Plaintext, stored only on the sender and recipient devices. |
| `Message.createdAt` | Instant | Required. Sender's clock. |
| `Message.expiresAt` | Instant | Required. `createdAt + 24 h` (FR-012, clarified). |
| `Message.status` | Enum `SENDING`, `DELIVERED`, `NOT_DELIVERED`, `RECEIVED` | Required. Outgoing: `SENDING → DELIVERED`, or `SENDING → NOT_DELIVERED`. Incoming: always `RECEIVED`. |
| `Message.deliveredAt` | Instant? | Set when the Ack arrives. |
| `Message.senderDisplayName` | String? | Channel posts only: the 1–32 character name the sender used. Null for private messages. |
| `Message.senderVerified` | Boolean | Channel posts only. Default `true`. `false` when the sender's keys were not yet known, so the post is shown as "unverified sender". |

**Outgoing message lifecycle** (FR-011 to FR-013):

```
          send()                      Ack received
 (new) ──────────▶ SENDING ─────────────────────────▶ DELIVERED
                     │
                     │ now ≥ expiresAt, no Ack
                     ▼
               NOT_DELIVERED ──resend()──▶ new Message (new messageId) in SENDING
```

The **outbox** is not a separate table: it is the set of own `Message` rows that are `OUTGOING`, unexpired, and either `SENDING` (private) or in `channel:nearby`. They are offered during inventory sync and rebuilt into frames on request, so they never count toward the relay cap (FR-027).

Channel messages use `SENDING` only until they are first sent to at least one neighbour, then become `DELIVERED` ("sent to mesh"). There is no per-recipient Ack for channel messages.

## RelayItem

Table `relay_item`. Packets this device holds **only to pass on** (FR-014, FR-023, FR-027). Contents are the sealed wire bytes. Private payloads can't be read here (FR-010).

| Field | Type | Constraints |
|---|---|---|
| `RelayItem.messageId` | String (32 hex) | Primary key. |
| `RelayItem.packetType` | Enum `DIRECT`, `CHANNEL`, `ACK` | Required. Announce packets are not stored. |
| `RelayItem.recipientPeerId` | String? | Set for `DIRECT` and `ACK`, used to drop items when an Ack is seen. |
| `RelayItem.frameBytes` | ByteArray | Required. The full encoded frame, at most 8 KiB. |
| `RelayItem.sizeBytes` | Int | Required. Equals `frameBytes.size`. |
| `RelayItem.hopsRemaining` | Int | 0–7 (FR-015). |
| `RelayItem.expiresAt` | Instant | Required. Copied from the packet, at most `createdAt + 24 h`. |
| `RelayItem.receivedAt` | Instant | Required. Used for drop-oldest eviction. |

**Rules**:
- **Cap**: `SUM(sizeBytes) ≤ 10,485,760`. Inserting an item first deletes the oldest `receivedAt` rows until the new item fits (FR-027).
- **Expiry**: rows with `expiresAt ≤ now` are deleted by a sweep every 5 minutes and before each inventory exchange.
- **Ack**: when an `ACK` for `messageId = X` is seen, the `DIRECT` relay item `X` is deleted.
- Packets addressed to this device are **not** stored here. They go to `Message` instead.

## SeenPacket

Table `seen_packet`. The deduplication set (FR-016).

| Field | Type | Constraints |
|---|---|---|
| `SeenPacket.messageId` | String (32 hex) | Primary key. |
| `SeenPacket.seenAt` | Instant | Required. Rows older than 25 h are pruned (R3). |

## Relationships

```
LocalIdentity 1 ── (implicit owner of all rows)
Peer 1 ── 0..1 Conversation(kind=DIRECT)
Conversation 1 ── * Message
RelayItem, SeenPacket: no foreign keys (they belong to the transport layer, not the user)
```

## Validation summary

| Rule | Source | Enforced in |
|---|---|---|
| `displayName` is 1–32 characters | FR-003 | `LocalIdentity.displayName`, `Peer.displayName` (rejected or cut off when decoding an Announce) |
| `text` is 1–1,000 characters | FR-009 | `Message.text`. The composer blocks sending and shows a counter (edge case). |
| lifetime 24 h | FR-012 | `Message.expiresAt`, `RelayItem.expiresAt` |
| hop limit 7 | FR-015 | `RelayItem.hopsRemaining`, frame header |
| relay cap 10 MB, drop oldest | FR-027 | `RelayItem` insert transaction |
