# Feature Specification: Offline Mesh Messaging

**Feature Branch**: `001-offline-mesh-messaging`

**Created**: 2026-11-28

**Status**: Draft

**Input**: User description: "MeshTalk: an Android app built with Jetpack Compose that lets people exchange messages with nearby devices over a local mesh network, working completely without any internet connection (no cellular data, no Wi-Fi internet, no servers)."

## Clarifications

### Session 2026-11-28

- Q: What is the oldest Android version MeshTalk must run on? → A: Android 8.0 (API 26) and newer.
- Q: Should background relaying be on or off by default? → A: On by default, with an ongoing notification and an easy switch to turn it off.
- Q: Should the shared Nearby channel be open or passphrase-protected? → A: Open to everyone in range for v1. Passphrase channels are deferred.
- Q: How long is a message held for an out-of-reach recipient? → A: 24 hours, for all message kinds, including relayed ones.
- Q: How much storage may relayed messages use, and what happens when it is full? → A: Up to 10 MB. The oldest relayed messages are dropped first, and the user's own messages are never dropped.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Chat directly with a nearby person (Priority: P1)

A person opens MeshTalk with no internet available (for example at a festival, on a hike, or during a network outage). They choose a display name, see a list of people nearby who also have MeshTalk open, pick one, and exchange text messages with them in a private conversation.

**Why this priority**: This is the smallest slice that delivers the app's core promise: talking to someone without internet. Everything else builds on it.

**Independent Test**: Put two phones in airplane mode with only local radios enabled, place them within a few meters, open MeshTalk on both, and exchange messages in both directions.

**Acceptance Scenarios**:

1. **Given** a first-time user with no internet connection, **When** they open the app, **Then** they can set a display name and start using it without creating an account or signing in.
2. **Given** two users within direct range with the app open, **When** either opens the "Nearby" list, **Then** the other appears in the list within 30 seconds.
3. **Given** two users in a conversation, **When** one sends a text message, **Then** the other sees it in that conversation and the sender sees its status change from "Sending" to "Delivered".
4. **Given** a user who reopens the app later, **When** they open an earlier conversation, **Then** the previous messages are still shown.

---

### User Story 2 - Reach people beyond direct range through other devices (Priority: P2)

A person wants to message a friend who is too far away for a direct link but is connected through other MeshTalk users in between. The message hops through those intermediate devices automatically until it arrives.

**Why this priority**: Multi-hop relaying is what turns a short-range chat into a mesh network and greatly extends reach, but the app is still useful without it.

**Independent Test**: Line up three phones so that A can reach B and B can reach C, but A cannot reach C directly. Send a message from A to C and confirm C receives it and A sees "Delivered".

**Acceptance Scenarios**:

1. **Given** A and C are out of direct range but both are in range of B, **When** A sends a message to C, **Then** C receives it without B's user having to do anything.
2. **Given** a device relays a message for others, **When** its user looks at their own conversations, **Then** the relayed message does not appear and its content cannot be read on the relaying device.
3. **Given** a message was sent to a recipient who is currently unreachable, **When** the recipient becomes reachable within the message's lifetime, **Then** the message is delivered and the sender's status updates to "Delivered".
4. **Given** a message cannot be delivered before its lifetime ends, **When** the lifetime ends, **Then** the sender sees the message marked "Not delivered" with an option to resend.

---

### User Story 3 - Talk with everyone nearby in a shared channel (Priority: P3)

A person wants to send one message that everyone nearby can read, such as "Meeting point is the north gate", without picking recipients one by one.

**Why this priority**: Broadcasting is valuable for groups and emergencies, but it builds on the discovery and relaying from Stories 1 and 2.

**Independent Test**: With three or more phones in the mesh, post a message in the shared "Nearby" channel and confirm every phone shows it.

**Acceptance Scenarios**:

1. **Given** several users in the mesh, **When** one posts in the shared channel, **Then** every user currently in the mesh sees it along with the sender's display name.
2. **Given** a user joins the mesh after a channel message was posted, **When** that message's lifetime has not ended, **Then** the user receives it.

---

### User Story 4 - Verify who you are talking to (Priority: P3)

Two people who meet in person want to be sure their private conversation is really with each other and not with someone using the same display name.

**Why this priority**: Display names are not unique, so a way to confirm identity protects against impersonation. It is not needed for basic use.

**Independent Test**: Two users compare a short verification code shown on each screen (or scan each other's code). After confirming, each sees the other marked as "Verified".

**Acceptance Scenarios**:

1. **Given** two users in a private conversation, **When** they open the contact's details, **Then** both screens show the same verification code.
2. **Given** a verified contact, **When** a different device later appears using the same display name, **Then** it is shown as a separate, unverified person.

---

### Edge Cases

- A user denies the permissions needed to find nearby devices: the app explains why they are needed and shows how to grant them, and does not crash or show a blank screen.
- A user's local radios are turned off: the app shows a clear "Radios off" state with a shortcut to turn them on.
- No one is nearby: the Nearby list shows an empty state saying the app is still searching.
- A device leaves range mid-conversation: messages that have not been sent stay queued and are retried automatically.
- The same message arrives through several routes: it is shown only once.
- A message exceeds the maximum length: the user is told before sending, and the message is not cut off silently.
- Two people use the same display name: they are shown as different people, told apart by a short identifier.
- The mesh is flooded with messages, or many messages are waiting to be relayed: relay storage stays within its 10 MB limit by dropping the oldest relayed messages, and the user's own messages are never dropped.
- The phone's storage is almost full: the app warns the user, and neither the app nor message history becomes unusable.
- The app is in the background: it keeps receiving and relaying messages for the user's chosen background setting, and notifies the user of new messages.

## Requirements *(mandatory)*

### Functional Requirements

**Offline operation**

- **FR-001**: The app MUST provide all features without any internet connection, cellular data, or remote server, and MUST NOT try to contact any internet service.
- **FR-002**: The app MUST work while the phone is in airplane mode, as long as the local short-range radios are turned on.

**Identity**

- **FR-003**: On first launch, the app MUST let the user choose a display name of 1–32 characters without creating an account.
- **FR-004**: The app MUST create a unique identity for the device on first launch and keep it until the app's data is cleared.
- **FR-005**: Users MUST be able to change their display name at any time without losing their identity or conversations.
- **FR-006**: The app MUST show a short identifier next to the display name so that people with the same name can be told apart.

**Discovery**

- **FR-007**: The app MUST find other MeshTalk users nearby automatically and list them with their display name and whether they are reachable directly or through other devices.
- **FR-008**: The Nearby list MUST refresh as people come into or go out of reach, without the user having to act.

**Private messaging**

- **FR-009**: Users MUST be able to send text messages of up to 1,000 characters to a single person.
- **FR-010**: Private message content MUST be readable only by the sender and the recipient. Devices that relay a message MUST NOT be able to read it.
- **FR-011**: Each sent message MUST show its status: Sending, Delivered, or Not delivered.
- **FR-012**: Messages to people who are out of reach MUST be kept and retried automatically until delivered or until the message's lifetime of 24 hours ends. The same 24-hour lifetime applies to private messages, shared channel messages, and messages relayed for others.
- **FR-013**: Users MUST be able to resend a message marked "Not delivered".

**Mesh relaying**

- **FR-014**: Every device running MeshTalk MUST relay messages for other users automatically, without showing those messages in its own conversations.
- **FR-015**: A message MUST travel through at most 7 relaying devices, so it cannot circulate forever.
- **FR-016**: A message that arrives more than once MUST be shown to the recipient only once.

**Shared channel**

- **FR-017**: The app MUST provide one shared "Nearby" channel. Messages posted there reach everyone currently in the mesh.
- **FR-018**: Shared channel messages MUST be clearly marked as public, so users know anyone nearby can read them.

**Verification**

- **FR-019**: The app MUST show a verification code for each private contact that is identical on both devices, and MUST let users mark a contact as verified after comparing codes.
- **FR-020**: The app MUST warn the user if a verified contact's identity changes.

**History and privacy**

- **FR-021**: Conversations and messages MUST be stored only on the device and kept after the app is restarted.
- **FR-022**: Users MUST be able to delete a single conversation, and to delete all their data and identity.
- **FR-023**: Messages relayed for others MUST be deleted from the relaying device once delivered or once their lifetime ends.
- **FR-027**: Messages held for relaying MUST use no more than 10 MB of storage on a device. When that limit is reached, the oldest relayed messages MUST be dropped first. The user's own messages MUST NOT count toward this limit or be dropped to make room.

**Background and notifications**

- **FR-024**: Background relaying MUST be on by default after first setup. While it is active, the app MUST keep receiving and relaying messages in the background, MUST show an ongoing notification saying so, and MUST notify the user of new private messages.
- **FR-025**: Users MUST be able to switch off background relaying at any time, from settings or from the ongoing notification. When it is off, the app only connects to the mesh while it is open.

**Permissions and status**

- **FR-026**: The app MUST explain each permission before requesting it and MUST show a clear state with steps to fix the problem when a permission is denied or the radios are off.

### Key Entities

- **Identity (Me)**: The local user. Has a unique identity created on the device, a changeable display name, and a short identifier derived from the identity.
- **Peer**: Another MeshTalk user who has been seen. Has an identity, a display name, a short identifier, a reachability state (direct, through relays, or unreachable), when they were last seen, and whether they have been verified.
- **Conversation**: A private thread with one peer, or the single shared Nearby channel. Holds an ordered list of messages and an unread count.
- **Message**: A unit of text. Has a unique ID, sender, recipient (one peer or the shared channel), text, time sent, lifetime, delivery status, and how many hops it has left.
- **Relay item**: A message this device is holding only to pass on to others. It cannot be read on this device, is not shown to the user, and is deleted once delivered or expired.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: With no internet, a first-time user can install the app, set a name, and send their first message to a nearby person in under 2 minutes.
- **SC-002**: With the app open on both phones, two devices within direct range find each other within 30 seconds in 95% of attempts. With both screens off, discovery may take up to 60 seconds to save battery.
- **SC-003**: In direct range, 95% of messages appear on the recipient's screen within 3 seconds of being sent.
- **SC-004**: Through up to 3 relaying devices, 90% of messages are delivered within 15 seconds while every device stays in range.
- **SC-005**: A message sent to someone who becomes reachable later is delivered within 30 seconds of them coming back into the mesh, if its lifetime has not ended.
- **SC-006**: In a 1-hour test, the app makes zero attempts to reach the internet.
- **SC-007**: A relaying device never shows or stores readable content of private messages that are not addressed to it (verified by inspecting what the device stores).
- **SC-008**: With background relaying on and the screen off, the app uses no more than 5% of the battery per hour on a typical device.
- **SC-009**: In usability tests, 90% of users complete the private-chat journey (Story 1) on their first try without help.

## Assumptions

- **Platform**: The app targets Android phones only, running Android 8.0 (API 26) or newer. Every requirement must work across that whole range. The user has asked for it to be built with Jetpack Compose; this is recorded here for the planning phase and is not a requirement on users.
- **Transport**: Devices talk to each other only through the phone's built-in short-range radios (for example, Bluetooth and peer-to-peer Wi-Fi). The exact choice is a planning decision. No extra hardware is needed. The phone must have Google Play Services installed, which needs no internet to work. Phones without it are told the app can't connect.
- **Range**: A direct link is expected to reach roughly 10–100 meters depending on the environment. The mesh extends reach through relaying devices.
- **Scale**: The app is designed for meshes of up to about 50 devices at once.
- **Content**: Version 1 sends text only. Photos, files, voice notes, and calls are out of scope.
- **Groups**: Version 1 has exactly one shared Nearby channel, open to anyone in range. Passphrase-protected channels and named private groups are out of scope.
- **Trust**: There are no accounts, servers, or central authority. Identity comes from the device, and trust comes from in-person verification.
- **Language**: The interface starts in one language and is built so translations can be added later. Translations themselves are out of scope for version 1.
- **Interoperability**: Only MeshTalk devices can communicate with each other. Compatibility with other mesh apps or with iOS is out of scope.
