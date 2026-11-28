# Contract: MeshTalk Wire Protocol v1

**Feature**: [../spec.md](../spec.md) | **Data model**: [../data-model.md](../data-model.md)

This is the only interface MeshTalk exposes to other devices. Every node must follow it exactly. Encoding is kotlinx-serialization-protobuf (R5). Field numbers are stable; new fields must be optional.

## Frame (outer envelope)

| # | Field | Type | Notes |
|---|---|---|---|
| 1 | `version` | uint32 | `1`. A receiver drops frames whose version it does not support. |
| 2 | `type` | enum | `ANNOUNCE=1`, `DIRECT=2`, `CHANNEL=3`, `ACK=4`, `INVENTORY=5`, `REQUEST=6` |
| 3 | `header` | `Header` | Present for types 1–4. |
| 4 | `body` | bytes | Body for the given type, encoded. |

Maximum encoded frame size: **8,192 bytes**. Larger frames are dropped.

## Header (routed packets: ANNOUNCE, DIRECT, CHANNEL, ACK)

| # | Field | Type | Notes |
|---|---|---|---|
| 1 | `messageId` | bytes(16) | Random. Deduplication key (FR-016). |
| 2 | `senderPeerId` | bytes(16) | |
| 3 | `recipientPeerId` | bytes(16)? | DIRECT and ACK only. |
| 4 | `createdAt` | int64 ms | |
| 5 | `expiresAt` | int64 ms | Must be `≤ createdAt + 24h + 5 min` skew allowance, otherwise dropped. |
| 6 | `hopsRemaining` | uint32 | Starts at 7. Relays decrement it before forwarding and never forward at 0 (FR-015). |

`hopsRemaining` is the **only** field that changes in transit, so it is left out of signatures and associated data.

## Bodies

### ANNOUNCE (presence, flooded every 60 s and on each new link)

| # | Field | Type |
|---|---|---|
| 1 | `signingPublicKey` | bytes(32) |
| 2 | `agreementPublicKey` | bytes(32) |
| 3 | `displayName` | string, 1–32 characters |
| 4 | `signature` | bytes(64): Ed25519 over `header(without hops) ‖ fields 1–3` |

Receiver checks: the signature is valid, and `senderPeerId == derivePeerId(keys)`. The hop distance it records is `7 - hopsRemaining + 1`. Announces are forwarded but never stored in the relay store.

### DIRECT (private message, FR-010)

| # | Field | Type |
|---|---|---|
| 1 | `hpkeEncapsulatedKey` | bytes(32) |
| 2 | `ciphertext` | bytes: `nonce(12) ‖ AES-256-GCM(InnerDirect)`, AAD = encoded header without hops. Key = HKDF-SHA256(ikm = X25519(ephemeral, recipient), salt = ephemeralPub ‖ recipientPub, info = "MeshTalk v1 direct"). Field 1 is the ephemeral public key. |

`InnerDirect` (only the recipient can see it): `text: string(≤1000 characters)`, `senderSignature: bytes(64)` (Ed25519 over `messageId ‖ recipientPeerId ‖ createdAt ‖ text`).

### CHANNEL (shared Nearby channel, FR-017, FR-018)

| # | Field | Type |
|---|---|---|
| 1 | `text` | string, ≤1000 characters, **plaintext** |
| 2 | `senderDisplayName` | string, 1–32 characters |
| 3 | `signature` | bytes(64): Ed25519 over `header(without hops) ‖ utf8(text) ‖ 0x00 ‖ utf8(senderDisplayName)` |

A signature can only be checked if the sender's keys are already known from an Announce. Otherwise the message is shown as "unverified sender" until the keys arrive.

### ACK (delivery receipt, FR-011)

| # | Field | Type |
|---|---|---|
| 1 | `ackedMessageId` | bytes(16) |
| 2 | `signature` | bytes(64): Ed25519 by the recipient of the original message, over `ackedMessageId ‖ header(without hops)` |

Header: `sender` = the original recipient, `recipient` = the original sender. Any node that sees a valid ACK deletes `RelayItem(ackedMessageId)` (FR-023). A node only deletes after checking the signature, which needs the ACK sender's keys from an earlier ANNOUNCE. The recipient also stores its own ACK as a relay item, so the ACK can reach the sender later through inventory sync.

### INVENTORY (link-local, never forwarded)

| # | Field | Type |
|---|---|---|
| 1 | `messageIds` | repeated bytes(16): IDs of unexpired RelayItems plus this node's own unacknowledged outgoing messages |

Sent by both sides right after a link connects, and again whenever new items arrive.

### REQUEST (link-local, never forwarded)

| # | Field | Type |
|---|---|---|
| 1 | `messageIds` | repeated bytes(16): IDs from the peer's inventory that this node has not seen |

The responder sends the requested frames unchanged (same `hopsRemaining` as stored).

## Node behaviour on receiving a routed packet

1. Drop it if decoding fails, the size is over 8 KiB, the version is unknown, or `expiresAt < now`.
2. Drop it if `messageId` is in SeenPacket. Otherwise insert it there.
3. Check the signature, or for DIRECT, check it after decrypting if this node is the recipient. Drop it if the check fails.
4. If this node is the recipient (DIRECT/ACK), or the packet is CHANNEL or ANNOUNCE, deliver it to the app layer.
   - On a DIRECT delivered here, the node creates and floods an ACK.
5. If `hopsRemaining > 0` and the packet is not DIRECT/ACK addressed only to this node: decrement, store it as a RelayItem (not ANNOUNCE), and forward it to all neighbours except the one it came from.

## Compatibility

- Version 1 nodes ignore unknown frame types and unknown fields.
- Any breaking change increments `version`.
