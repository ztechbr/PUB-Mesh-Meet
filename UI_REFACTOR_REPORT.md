# UI/UX Refactor Report

**Decision record**: [ADR-0019](docs/adr/0019-redesign-visual-social-dark-first.md) · **Date**: 2026-11-28 · **Scope**: presentation layer only

The app keeps the same functionality, architecture, communication mechanisms and business rules, with a new visual identity: a dark-first social look in coral and lilac, tuned for low-light venues such as pubs, bars and concerts.

## 1. Baseline (Phase 1 analysis)

| Area | Before |
|---|---|
| Theme | Material 3 defaults with **dynamic system colour** (wallpaper-based); no brand colours |
| Typography | System Roboto; no type scale |
| Shapes / spacing | Ad-hoc `dp` values in every screen; no tokens |
| Window | `Theme.Material.Light.NoActionBar` (white flash before Compose, even in dark mode); no app icon |
| Screens | Onboarding (3 steps), Home, Nearby, Chat (private + channel), Contact, Settings |
| Components | `StatusBanner`, `PeerRow` (list item), `MessageBubble` |
| Tests | 38 `:core`, 10 app unit, 9 instrumented (Room + Compose UI) |

**Not present in this codebase**, so not redesigned (the instruction says "apply only to existing screens"): groups/communities, founder/administrator/monitor roles, administration screens, profile photos, interests, a profile screen, a custom splash screen, bottom navigation, BLE RSSI. See [§7](#7-limitations-and-items-not-done).

## 2. Design system (Phase 2)

| File | Contents |
|---|---|
| `ui/theme/Color.kt` | Brand palette from the instruction (`#121216`, `#1C1C24`, `#292933`, coral `#FF6B57`/`#E94F49`, lilac `#A78BFA`, amber `#FFB86B`, success/warning/error, text, outline); dark and light `ColorScheme`s; `MeshTalkColors` (success, warning, accent, gradients) via `CompositionLocal`; avatar palette |
| `ui/theme/Typography.kt` | Plus Jakarta Sans (headings, names) + Inter (body, buttons), **bundled variable fonts**; the instruction's scale: 32/26/24/20/18/16/15/14/12 sp |
| `ui/theme/Shape.kt` | 24 dp profile cards, 16 dp cards/buttons, 14 dp inputs, 24 dp chips, pills |
| `ui/theme/Dimensions.kt` | `Spacing` 4/8/12/16/24/32/48 dp, 20 dp screen padding; `Sizes` (48 dp touch target, 52 dp buttons, avatar sizes) |
| `ui/theme/Theme.kt` | `MeshTalkTheme` (same name): brand schemes; dynamic colour removed; still follows the system light/dark setting |
| `res/values{,-night}/themes.xml`, `colors.xml` | Window theme with the brand background (no white flash; Android 12+ launch splash uses it) |
| `res/drawable/ic_launcher_foreground.xml`, `res/mipmap-anydpi-v26/` | New adaptive app icon (speech bubble with mesh nodes), shown on the system splash |
| `res/font/`, `third_party/fonts/` | Font files and their OFL 1.1 licences |

**Accessibility choices**: dark ink (`#16100F`) on coral, lilac and amber fills, instead of white, so button and bubble text passes WCAG AA. Status is always shown with text or an icon, never colour alone. All sizes are in `sp` (font scaling) and touch targets are at least 48 dp.

### Reusable components (`ui/components/`)

| Component | New / updated | Purpose |
|---|---|---|
| `PrimaryButton`, `SecondaryButton` | New | Gradient coral CTA / outlined (optional destructive); 150 ms press scale |
| `ParticipantAvatar`, `AvatarStack` | New | Initials on a tint derived from the peer id (no photos exist); verified badge |
| `ConnectionStatus` | New | Dot + label pill; colour animates in 250 ms |
| `MeshRadar` | New | Radar of existing `hopDistance` data (see Nearby) |
| `EmptyState`, `ConfirmationDialog` | New | Consistent empty states and destructive confirmations |
| `StatusBanner` | Updated | Rounded warning card with icon; animated in/out |
| `PeerRow` | Updated | Profile-style card: avatar, name, short id, proximity pill, collision warning |
| `MessageBubble` | Updated | Asymmetric bubbles, coral outgoing; status icon + text; Resend |

## 3. Screen-by-screen changes (Phase 3)

| Screen | Visual improvements | Before | After |
|---|---|---|---|
| Onboarding: name | Step indicator (1 of 3), logo hero, 32 sp headline, avatar preview card, gradient Continue, entrance animation (300 ms) | [before](docs/ui-refactor/before/01-onboarding-name.png) | [after](docs/ui-refactor/after/01-onboarding-name.png) |
| Onboarding: permissions | Icon tiles for each reason, same Grant / Not now logic | [before](docs/ui-refactor/before/01b-onboarding-permissions.png) | [after](docs/ui-refactor/after/01b-onboarding-permissions.png) |
| Onboarding: background | Relay switch in a card, same default (on) | [before](docs/ui-refactor/before/01c-onboarding-background.png) | [after](docs/ui-refactor/after/01c-onboarding-background.png) |
| Home | Hierarchy from the instruction: **session card** (connection status from the router's existing `linkCount`, number of reachable people, avatar stack, primary "People nearby" button) → channel card (lilac) → conversations with avatars and coral unread badges → empty state. The FAB became the card's button (same destination) | [before](docs/ui-refactor/before/02-home.png) | [after](docs/ui-refactor/after/02-home.png) · [light](docs/ui-refactor/after/02-home-light.png) |
| Nearby | **Radar**: inner ring = direct link, outer ring = through other phones (existing `hopDistance`); avatars spread evenly on each ring; angle is decorative, and an on-screen legend plus a TalkBack description say rings aren't distance or direction. Below: profile-style peer cards | [before](docs/ui-refactor/before/03-nearby.png) | [empty](docs/ui-refactor/after/03-nearby.png) · [with people*](docs/ui-refactor/after/03b-nearby-with-peers.png) · [cards, light*](docs/ui-refactor/after/03c-peer-cards-light.png) |
| Chat: channel | `#` avatar header, public info strip, date separators ("Today"), pill composer with a round coral send button, empty state | [before](docs/ui-refactor/before/04-chat-channel.png) | [after](docs/ui-refactor/after/04-chat-channel.png) |
| Chat: private | Avatar + proximity pill in the header (tap opens Contact), **end-to-end encrypted** strip (true for private messages, ADR-0009), delivery status icons, Resend, collision warning | — | [components*](docs/ui-refactor/after/05-chat-private-components.png) |
| Contact | Large avatar, verified chip, verification-code card in monospace coral, QR always black on white (scannable in any theme), confirmation dialog for deleting | — | — (needs a real peer) |
| Settings | Sections in cards: Profile (avatar, name, save), Relaying (switch, storage progress bar with explanation), Danger zone (outlined red button + confirmation) | [before](docs/ui-refactor/before/06-settings.png) | [after](docs/ui-refactor/after/06-settings.png) |

\* Rendered by `UiPreviewCaptureTest` with **sample data in test code only**, because an emulator can't run Nearby Connections and so never shows other people. The test is skipped on normal runs (it needs `-e captureScreens true`).

"After" screenshots were taken in dark mode on an Android 16 emulator; "before" screenshots were taken in the light default theme the old build used.

### Animations (Phase 3)

All use native Compose APIs and take 150–300 ms: onboarding entrance (`AnimatedVisibility`), step indicator width (`animateDpAsState`), button press scale (`animateFloatAsState`), connection status colour (`animateColorAsState`), banner show/hide, list item appearance (`animateItem`). The radar sweep (`rememberInfiniteTransition`, 4 s) is the only continuous animation: it runs only while Nearby is open and is static when system animations are off. No animation changes state or triggers communication.

## 4. Validation (Phase 4)

| Check | Result |
|---|---|
| `./gradlew check` (lint, unit tests, `verifyNoInternetPermission`) | **Pass**. Lint: 0 errors, 14 warnings (none introduced by the refactor except a harmless `ObsoleteSdkInt` on `mipmap-anydpi-v26`, which is needed for the adaptive icon to link). One run failed inside lint's analysis worker (not a lint finding); a re-run passed. |
| `:core` tests | **38 / 38** pass (unchanged; no `:core` code was modified) |
| App unit tests | **13 / 13** pass (10 existing + 3 new in `PresentationLogicTest`: date separators, initials, radar rings and even spacing) |
| Instrumented tests (Android 16 emulator) | **11 / 11** pass (9 existing + 2 new: status is text, radar has a screen-reader description); 3 screenshot-capture tests skipped by design |
| `./gradlew :app:assembleDebug` / `assembleRelease` | Builds |
| Manual run on emulator | Onboarding, home, nearby, channel post, settings and navigation all work; no crashes |
| Merged manifest | Still no `INTERNET` permission |
| **Physical Bluetooth / Nearby behaviour** | **Not validated**: emulators can't run Nearby Connections. Discovery and messaging code was not changed, but the redesigned screens haven't been seen with real peers on real phones (quickstart V1–V15 still pending). |

## 5. Modified files

**Presentation (`app/src/main/kotlin/app/meshtalk/ui/`)**
- New: `theme/Color.kt`, `theme/Typography.kt`, `theme/Shape.kt`, `theme/Dimensions.kt`; `components/Buttons.kt`, `components/Avatar.kt`, `components/ConnectionStatus.kt`, `components/EmptyState.kt`, `components/ConfirmationDialog.kt`, `components/Radar.kt`
- Updated: `theme/Theme.kt`, `components/StatusBanner.kt`, `components/PeerRow.kt`, `components/MessageBubble.kt`, `onboarding/OnboardingScreens.kt`, `home/Home.kt`, `nearby/Nearby.kt`, `chat/ChatScreen.kt`, `contact/Contact.kt`, `settings/Settings.kt`

**Resources and manifest**
- New: `res/font/plus_jakarta_sans.ttf`, `res/font/inter.ttf`, `res/values/colors.xml`, `res/values/themes.xml`, `res/values-night/colors.xml`, `res/values-night/themes.xml`, `res/drawable/ic_launcher_foreground.xml`, `res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`
- Updated: `AndroidManifest.xml` (window theme, app icon only)

**Tests**: new `app/src/test/.../ui/PresentationLogicTest.kt`, `app/src/androidTest/.../ui/UiPreviewCaptureTest.kt`; updated `app/src/androidTest/.../ui/Us1UiTest.kt` (2 tests added, existing ones unchanged)

**Docs and licences**: `docs/adr/0019-…md`, `docs/adr/README.md`, `docs/ui-refactor/{before,after}/`, `third_party/fonts/`, `NOTICE`, `README.md`, this report

## 6. Changes outside a pure "screen" scope (all presentation-related, documented)

| Change | Why |
|---|---|
| `HomeViewModel` now also reads `MeshController.router.linkCount` and `PeerRepository.observeNearby()` | The instruction's home hierarchy needs connection status and nearby count. **Read-only**: existing flows, no new behaviour. |
| `NearbyViewModel` reads the profile display name | To show "you" in the centre of the radar. Read-only. |
| `AndroidManifest.xml` theme + icon | Removes the white flash and gives the system splash a logo. No initialisation change. |
| Dynamic system colour removed | It overrode the brand palette. The light/dark system setting is still respected. |

## 7. Preserved contracts

Unchanged: everything in `:core` (protocol, crypto, router, relay policy), `NearbyTransport` (no scanning, interval or discovery changes), `MeshService`/`MeshController`, Room schema and DAOs, repositories, `ChatViewModel`/`OnboardingViewModel`/`ContactViewModel`/`SettingsViewModel` logic, navigation routes and parameters, permission flow, the INTERNET guarantee, and every public composable signature used by navigation and tests (`NameContent`, `NearbyContent`, `ChatComposer`, `PeerRow`, `MessageBubble`, `StatusBanner`, `NameCollisionBanner`). Existing test tags and texts were kept. **No new Gradle dependencies**; only bundled font files were added.

## 8. Limitations and items not done

- **Not in the codebase, so not built**: groups/communities, admin/monitor dashboards and permissions, profile photos and interest chips, a profile screen, bottom navigation, and a custom splash screen (the system splash now uses the brand background and icon). Each would need its own spec and ADR.
- **No swipe gestures**: there is no swipe business action to call.
- **Radar** shows hop distance, not physical proximity (there is no RSSI). The legend says so, but this should be tested with users.
- **Contact screen** has no screenshot: it needs a real peer.
- **APK size** grows by about 1 MB because of the two variable fonts.
- **Strings** are still hard-coded in Kotlin (task T069 remains open).
- **Physical-device validation** is still pending (see §4).
