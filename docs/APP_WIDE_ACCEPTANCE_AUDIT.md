# LRPM HYMNAL — App-Wide Acceptance Audit

Audit date: 30 December 2026  
Repository: `liferestorationpowerministry/lrpm-hymnal`  
Branch: `main`

This is a source-and-CI audit, not a claim that every interaction has been exercised on a physical Android phone. A successful Gradle build proves compilation and packaging only; it does not prove that every button, external provider, audio track, or lifecycle behaviour works at runtime.

## Release status

**Not release-ready.** The app compiles, but several approved core features remain incomplete or are wired to the wrong behaviour. Do not describe the instrumental Listen player, full first-run experience, or complete menu as finished.

## First launch and returning launch

| Check | Current source status | Acceptance requirement / gap |
|---|---|---|
| Branded splash | Implemented; 20 colour/background variants | Verify official logo artwork and seasonal visuals on device. The 20 variants are palette variants, not the 20 illustrated V8 scenes. |
| Splash duration | Updated to an 8-second minimum | Verify actual display timing on device. |
| Reopen within 10 minutes | Source uses persisted last-opened timestamp | Test cold launch, process recreation and app resume after backgrounding. |
| Scripture welcome | Added as first-run screen after splash | Confirm it appears once, then proceeds to account access. |
| Register/sign in before hymnal | Account screen is the first access gate after Scripture | Verify registration, sign-in, guest entry, verification and password recovery with live Supabase settings. |
| Terms acceptance | One-time local acceptance dialog exists | Full legal wording and versioned policy acceptance still require review. |
| Separate Privacy Policy / Terms screens | Not implemented | Required menu destinations and readable legal pages are missing. |

## Main navigation and global controls

| Check | Current source status | Acceptance requirement / gap |
|---|---|---|
| Five fixed bottom tabs | Present in exact order: Home, Hymns, GIDEON AI, Profile, Ministry | Verify all destinations and state preservation on device. |
| GIDEON floating bubble | Draggable, app-level overlay; hidden on GIDEON AI tab | Verify drag boundaries and tap behaviour on every screen and screen size. It is shown after a user enters as a guest or member. |
| Bubble above bottom navigation | Position is clamped above the main-screen bottom navigation | Verify no overlap with mini-player, system insets, keyboard or smaller displays. |
| Hamburger menu | Present from Home | Menu is incomplete; see below. |
| Back navigation | Present in major secondary screens | Needs systematic back-stack and Android system-back testing. |

## Hamburger menu

Currently present: Browse hymn collections, GIDEON AI, My favourites, Recently opened, My profile, Ministry, Settings, Help & support, Share LRPM HYMNAL, About LRPM HYMNAL.

Still required from the approved menu discussions:
- Recently played (instrumental playback history).
- My playlists (full create, edit, reorder, delete and playback).
- Downloads (audio and offline content management).
- Privacy Policy.
- Terms & Conditions.
- Notifications/reminders preferences.

Do not add menu rows that lead to placeholder screens. Each item must have a real destination and working actions.

## Home and Ministry

- Home has the branded header, welcome banner, hymn search, Hymn of the Day, four language cards/counts, recent hymns, personal library shortcuts, worship tools, GIDEON shortcut, daily Scripture and published announcements.
- Do not place the Prophetess biography or portrait on Home.
- Ministry has the crystalline navy/gold presentation, Prophetess portrait and ministry details, service schedule, address, directions, phone/WhatsApp, social links, website and MoMo information.
- MoMo recipient must remain **Mama Mary Sosoo**.
- Ministry details and external links still need physical-device verification.

## About the app and developer

The About entry is in the Home hamburger menu. The updated About content now has separate **About the App** and **About the Developer** sections and credits:

**GIDEON GALLEY-FIADONU — IT DEPARTMENT, LIFE RESTORATION POWER MINISTRY**

It identifies his work on LRPM HYMNAL, the LRPM BIBLE Android app and the LRPM ministry website (`https://lrpm.floot.app`). Verify the complete scrollable dialog and website link on device.

## Hymn repositories and reader

Current bundled JSON loader counts:
- English: 12
- Twi: 1
- Ewe: 0
- Ga: 0
- Total: 13

The four independent repositories and basic search/detail/reader controls exist. The catalogue is far from the requested collection target. Empty Ewe and Ga repositories must not be presented as populated. Validate every record's full lyrics, number, language, attribution, source and rights before expanding.

Reader source includes font-size and line-spacing sliders, keep-screen-awake, favourites, notes, verse bookmarks, copy/share and add-to-worship-set behaviour. A dedicated bookmark library and complete playlist/session management remain pending.

## Critical Listen / player correction

**BLOCKER — the current hymn-detail Listen button is incorrectly wired to Android Text-to-Speech.**

The user explicitly requires Listen to mean a real instrumental arrangement, not spoken lyrics. TTS may remain a separate Read Aloud feature.

Required instrumental implementation:
- Licensed/approved instrumental recordings associated with the correct hymn.
- Instrument/arrangement selection and tempo controls.
- Playback progress, seek, queue, previous/next, pause, stop and cancel.
- Synchronized lyrics where timing data exists.
- Background playback through Media3 ExoPlayer, MediaSession and a foreground media service.
- Notification and lock-screen controls.
- Offline recording downloads, progress, retry, cancellation and storage management.
- A compact mini-player only while instrumental audio is actively playing; hide it when paused/stopped; include pause, stop and cancel.

Current source has Media3 dependencies but no confirmed ExoPlayer service, MediaSession service, licensed audio catalogue or instrumental download implementation. The current mini-player is a read-aloud dock and does not satisfy the approved instrumental mini-player behaviour.

## GIDEON AI

Source includes chat history, new conversation, styled responses, like/dislike controls, retry, copy, read aloud, long-press edit/resend for user messages, and an animated non-human radiant emblem.

Still requiring verification:
- Live Edge Function deployment and configured server-side provider secret.
- Provider/model/source privacy guard in the deployed function, not just repository source.
- Like/dislike persistence and feedback destination.
- Grounding responses in actual hymn catalogue records.
- Voice input and offline behaviour.
- Chat history deletion and privacy controls.

Never expose provider, model, gateway, API or infrastructure details in GIDEON's user-facing replies.

## Profile, accounts, settings and backend

- Guest entry and Supabase email/password account operations exist in source.
- Password reset and Google sign-in entry points exist; Google OAuth configuration must be verified in Supabase.
- Supabase favourites/history/announcements are wired in source; test RLS and outage handling.
- Cloud playlist sync is not implemented.
- Resend is not integrated/verified for production email delivery.
- Settings currently focuses on app-language selection and confirmation. Full theme controls, notification preferences, privacy controls and accessibility settings remain incomplete.
- Full Twi/Ewe/Ga interface localisation is not implemented.

## Offline, accessibility, security and quality

- Bundled hymn reading and local favourites/history/notes/bookmarks are intended to work offline.
- Verify network loss, cold start offline, corrupt local records, storage pressure and account sign-out.
- Accessibility: test TalkBack, font scaling, contrast, touch targets, keyboard navigation and TTS language support.
- Security: confirm RLS, deep-link validation, no privileged key in APK, safe account deletion and privacy disclosure.
- No physical-device crash-free claim is permitted until device testing is completed.

## CI result recorded before this audit update

GitHub Actions run `52691831976` completed successfully for commit `8b50fe7908e6552d7c15937c8552c600966c8b21`:
- Checkout: passed
- JDK 17 setup: passed
- Gradle setup: passed
- `:app:assembleDebug`: passed
- APK artifact upload: passed

This verifies compilation/package creation for that commit only. It does not verify the later first-launch/About changes or any runtime behaviour. A new CI run is required for those changes.

## Required release gate

Do not mark the app complete until:
1. The latest commit builds and the APK artifact is retrievable.
2. First-launch, Scripture, account/guest, terms and returning-launch flows are exercised.
3. Every visible button is mapped to a working action and tested.
4. All five tabs, drawer items, back navigation and floating GIDEON bubble are tested.
5. Instrumental Listen and its active-only mini-player are implemented with licensed audio and tested in background/offline states.
6. The hymn catalogue passes language, completeness, attribution and rights validation.
7. Supabase/Auth/Edge Function/email configuration is verified against live services.
8. Accessibility, privacy/security and physical-device crash checks pass.
