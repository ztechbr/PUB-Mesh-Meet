# Contract: Screens and Navigation

**Feature**: [../spec.md](../spec.md)

What each Compose screen must show and do. Tests in `app/src/androidTest` check against this.

| Route | Screen | Must show | Actions | Spec |
|---|---|---|---|---|
| `onboarding/name` | Choose name | Name field (1–32 characters, live validation), short-ID preview | Continue (disabled while the name is invalid) | FR-003, FR-006 |
| `onboarding/permissions` | Permissions | A plain explanation of each permission group, shown **before** the system dialog | Grant, Not now | FR-026 |
| `onboarding/background` | Background relaying | Explains it is on by default and what the ongoing notification means | Continue (on), Turn off | FR-024, FR-025 |
| `home` | Conversations | The shared "Nearby" channel pinned on top, private conversations sorted by last message, unread badges | Open conversation, open Nearby people, settings | FR-017, FR-021 |
| `nearby` | Nearby people | Peers with name + `#ABCD`, a Direct/Relayed/Unreachable badge, a Verified badge. Empty state: "Searching for people nearby…" | Tap a peer to open the DM | FR-006, FR-007, FR-008 |
| `chat/{conversationId}` | Chat | Messages in order with a Sending/Delivered/Not delivered indicator, a character counter (shown from 900), and a public banner on the channel | Send (blocked above 1,000 characters), Resend on Not delivered, open contact | FR-009, FR-011, FR-013, FR-018 |
| `contact/{peerId}` | Contact details | Name, short ID, 12-digit verification code, QR code, verified state, name-collision warning | Mark verified, delete conversation | FR-019, FR-020, FR-022 |
| `settings` | Settings | Edit display name, background relaying switch, relay storage used (MB of 10) | Delete all data (with confirmation) | FR-005, FR-022, FR-025, FR-027 |

## Global status states (banner on `home`, `nearby`, `chat`)

| State | Trigger | Banner |
|---|---|---|
| `PermissionsMissing` | A required permission was denied | "MeshTalk needs permission to find people nearby" + **Fix** |
| `RadiosOff` | Bluetooth or location services are off | "Turn on Bluetooth and Location to connect" + **Open settings** |
| `PlayServicesMissing` | Google Play Services is unavailable or outdated | "This phone can't use nearby connections" |
| `StorageLow` | Free space under 50 MB | "Phone storage is almost full" |

## Notifications

- **Ongoing** (while the service is running): "MeshTalk is relaying messages", with the action **Stop**.
- **New private message**: sender name + preview. Tapping it opens `chat/dm:{peerId}`.
