# LRPM HYMNAL — Third Advanced Features Expansion
Status: **approved roadmap; not evidence of implementation**  
Scope: additive to the master requirements and first two expansions. Preserve every approved decision.

## Product invariants
- Native Kotlin/Jetpack Compose Android app; package `org.lrpm.hymnal`.
- Exactly five bottom tabs, in order: Home, Hymns, GIDEON AI, Profile, Ministry.
- Four independent repositories: English, Twi, Ewe and Ga. Do not substitute or auto-translate lyrics.
- Navy, gold and ivory identity; guest browsing; offline-first reading.
- App interface language changes only in Settings and only after explicit confirmation.
- No projector/casting, no separate Favorites tab, no user-facing Admin section, no long-press-only details, no Firebase branding, no WebView.
- Never fabricate lyrics, recordings, metadata, sources, copyright status or completed implementation.

## Implementation status definitions
- **Implemented in source**: code exists, but may not yet be verified on a device.
- **Tested and verified**: automated/build/device test evidence exists for the stated behaviour.
- **Pending**: not implemented or not fully integrated.
- **Blocked**: requires missing licensed content, credentials, provider configuration, user-supplied assets or external approval.

## Feature specifications

Each feature below defines purpose, primary screen, interaction, data, offline behaviour, error handling and acceptance tests. Shared engineering rules apply: persist user-owned data transactionally; validate all remote data; keep secrets server-side; expose useful retry messages; never silently discard user data.

### 1. Advanced Music Player
- **Purpose:** reliable playback of genuine, approved instrumental recordings.
- **Screens:** full-screen Player, compact mini-player overlay, queue sheet; Android media notification and lock screen.
- **Interaction:** play/pause/stop/close; previous/next; seek and remaining time; repeat-one/repeat-all/shuffle; reorder/remove queue entries; speed/volume where supported; resume position; sleep timer.
- **Data:** hymn ID, recording ID, instrument/arrangement, licensed asset URI, duration, queue order, repeat/shuffle state, playback position and download state. Use Android Media3 ExoPlayer + MediaSession/foreground media service; do not treat TTS as music.
- **Offline:** play verified downloaded files; persist queue and position locally.
- **Errors:** missing/invalid file, expired remote URL, decoder failure, audio-focus loss, phone call, Bluetooth disconnect and storage removal must pause/recover gracefully and preserve queue.
- **Tests:** instrumented playback tests with approved test audio; notification/lock-screen controls; background lifecycle; interruptions; queue ordering; seek/resume; repeat/shuffle; offline playback; no-audio state. **Status: Pending; Media3 libraries are present but no verified music service or licensed recordings are confirmed.**

### 2. Advanced Choir Training
- **Purpose:** structured group and individual hymn practice.
- **Screens:** Choir Practice hub, session editor, verse practice, practice history.
- **Interaction:** create sessions; choose hymns and verses; loop selected sections; lower tempo and increase gradually; save practice playlists; mark learning progress; optionally record/replay a performance after permission.
- **Data:** practice session, hymn/verse IDs, tempo plan, completion state, recording URI and consent timestamp.
- **Offline:** sessions, progress and local recordings remain available offline.
- **Errors:** microphone denial, insufficient storage, interrupted recording and unavailable reference recording must produce clear recovery options.
- **Tests:** verse loop boundaries, tempo progression, microphone permission, recording lifecycle, deletion, storage limits and session persistence. Reference comparison is blocked until a licensed reference track and an evaluated comparison method exist. **Status: Pending/partly blocked.**

### 3. Hymn Learning Academy
- **Purpose:** help users learn and memorise verified hymn text.
- **Screens:** Academy home, lesson, exercise, results/progress.
- **Interaction:** one-verse-at-a-time mode; hide/reveal lyrics; missing-word, next-verse, hymn-number, theme, author/composer quizzes; repeat missed questions; show explanations.
- **Data:** source hymn ID, exact verse text, exercise type, answer key, attempts, score and progress. Generate exercises only from validated catalogue fields; never invent missing metadata.
- **Offline:** all exercises based on bundled/downloaded hymns work offline; progress stored locally and optionally synced.
- **Errors:** incomplete lyrics disable affected exercise types with an explanation; corrupted progress is recoverable from last valid local state.
- **Tests:** answer validation, verse ordering, missing-word generation, progress persistence, language correctness and incomplete-record safeguards. **Status: Pending.**

### 4. Advanced Hymn Information
- **Purpose:** present reliable scholarly and devotional context.
- **Screens:** normal hymn reader details section and linked author/composer profile panels.
- **Interaction:** open background, biography, dates, original language, translation lineage, references, themes and related hymns; show source/copyright note.
- **Data:** versioned, attributable metadata with source URL/citation, verification state and rights notes.
- **Offline:** cache verified metadata alongside hymn records.
- **Errors:** absent or disputed facts display “Not verified/Not available”; do not infer dates or rights.
- **Tests:** provenance display, unknown fields, disputed metadata, related-hymn accuracy and no invented attributions. **Status: Pending; reader currently displays only metadata supplied in records.**

### 5. Intelligent Hymn Recommendations
- **Purpose:** find suitable hymns for user intent and occasion.
- **Screens:** Home recommendation cards, Hymns filters, GIDEON AI results.
- **Interaction:** choose theme/occasion; dismiss recommendation; view reason; avoid recently dismissed/repeated results.
- **Data:** verified categories, lyrics index, language, user dismissals and recommendation history.
- **Offline:** deterministic category/keyword recommendations from local catalogue.
- **Errors:** if no suitable hymn exists, say so and offer adjacent verified themes; do not fabricate results.
- **Tests:** category matching, language filters, repeat suppression, dismissal persistence and empty-catalogue behaviour. **Status: Pending beyond basic categories.**

### 6. Advanced Search
- **Purpose:** retrieve hymns from partial/uncertain user recollection.
- **Screens:** Hymns search and GIDEON AI.
- **Interaction:** spoken query, typo-tolerant and partial lyric search, remembered chorus, Bible reference, theme, author/composer, digital ID, language, instrument availability and downloaded-only filters; suggestions while typing; saved/frequent queries.
- **Data:** local full-text index with language-aware tokenisation; optional server index for remote catalogue; search history is private and clearable.
- **Offline:** exact, partial and fuzzy search over locally available records.
- **Errors:** permission denial for speech falls back to typing; no-match results suggest nearby verified matches without claiming equivalence.
- **Tests:** accent/diacritic handling, Twi/Ewe/Ga tokenisation, typo cases, partial lyrics, filters, voice permission and offline index. **Status: Partly implemented (basic search and recent queries); advanced matching and voice search pending.**

### 7. Four-Language Experience
- **Purpose:** accurate independent hymn repositories and fully localised interface.
- **Screens:** language-specific Hymns collections; Settings for interface language; linked-version panel only when verified.
- **Interaction:** select hymn repository independently; compare only confirmed equivalent versions; app language change requires Settings confirmation.
- **Data:** BCP-47/language codes, original numbering, script validation, verified equivalence links and source/rights records.
- **Offline:** downloaded language records and indexes remain searchable.
- **Errors:** missing language data never falls back to another language; malformed text is quarantined from publication.
- **Tests:** Twi/Ewe/Ga Unicode round-trip, punctuation, language isolation, numbering, translation-link validation and Settings-only confirmation. **Status: Pending in content completeness and full interface localisation.**

### 8. Advanced Personal Library
- **Purpose:** organise a user's hymns and worship materials.
- **Screens:** Profile library, Favorites within Hymns, playlist editor, history and downloads.
- **Interaction:** create/rename/reorder/duplicate/delete playlists; manage favorites, notes, bookmarks, recent/most played and downloaded records.
- **Data:** local relational records keyed by stable hymn IDs; cloud sync for authenticated users only, with conflict timestamps.
- **Offline:** all personal library operations work locally and queue sync changes.
- **Errors:** sync conflicts are resolved without deleting either side; destructive actions require confirmation; export before account deletion where appropriate.
- **Tests:** reorder, duplicate, delete confirmation, offline edits, conflict merge, migration and data retention. **Status: Partly implemented (local worship sets, favorites, history, notes and verse bookmarks); full playlist editing/sync pending.**

### 9. Worship Sessions
- **Purpose:** prepare and run an ordered worship plan.
- **Screens:** Worship Session builder and session player.
- **Interaction:** add opening/closing hymns, reorder queue, add/remove, save reusable sessions, continuous playback and occasion collections.
- **Data:** session title, ordered hymn IDs, roles/sections and playback settings.
- **Offline:** saved session and available downloaded audio work offline.
- **Errors:** missing hymn/audio is identified before playback; skip unavailable media without losing session order.
- **Tests:** session persistence, queue order, next-track transition, empty session and unavailable asset handling. **Status: Pending; existing worship sets are local ID collections only.**

### 10. Hymn Image Creator
- **Purpose:** produce complete, shareable hymn cards.
- **Screens:** hymn reader share menu and image preview/editor.
- **Interaction:** choose tasteful background, preview paginated image, save/share; include every verse, hymn number, language, LRPM identity and verified attribution.
- **Data:** hymn text, layout settings, rendered page dimensions and generated image files.
- **Offline:** rendering and saving work offline.
- **Errors:** never silently truncate; split long hymns into numbered pages; report storage/share failures.
- **Tests:** long-hymn pagination, final-verse inclusion, Unicode fonts, text overflow, image dimensions and share intent. **Status: Pending.**

### 11. Notifications and Reminders
- **Purpose:** optional, respectful worship and practice reminders.
- **Screens:** Settings > Notifications; reminder editor.
- **Interaction:** configure daily/morning/evening/practice reminders, quiet hours and categories; disable individually or globally.
- **Data:** reminder schedule, timezone, enabled state and notification preferences.
- **Offline:** scheduled reminders run locally; announcements require network.
- **Errors:** Android notification permission denial and exact-alarm restrictions show clear settings guidance; timezone changes recalculate schedules.
- **Tests:** permission denial, quiet hours, timezone/DST changes, disable-all and no duplicate schedules. **Status: Pending beyond basic notification entry points.**

### 12. Accessibility
- **Purpose:** make reading and navigation comfortable for older and disabled users.
- **Screens:** app-wide, with controls in Settings and reader.
- **Interaction:** large text, contrast, TalkBack labels/semantics, touch targets, read-aloud and adjustable speech rate.
- **Data:** local accessibility preferences; respect Android font scaling.
- **Offline:** all visual accessibility and device TTS features work offline subject to installed language voices.
- **Errors:** unsupported TTS language is disclosed; do not silently read in a different language.
- **Tests:** TalkBack traversal, font scaling, contrast checks, touch target audit and supported/unsupported TTS locales. **Status: Partly implemented (TTS and some reader sizing); full audit pending.**

### 13. GIDEON AI
- **Purpose:** catalogue-grounded Christian and hymnal assistant.
- **Screens:** GIDEON AI tab, voice input and results.
- **Interaction:** voice-to-text, spoken responses, remembered-phrase lookup, explanation, related-hymn comparison, learning help and playlist creation; clear chat history.
- **Data:** actual catalogue search results passed as context; conversation history under user control; server-side model credentials only.
- **Offline:** catalogue search and basic deterministic help remain available; generative responses clearly report offline unavailability.
- **Errors:** rate limits, timeout, missing server secret and uncertain answers produce honest messages; never impersonate God or clergy.
- **Tests:** retrieval grounding, hallucination checks, empty result, rate limits, chat deletion, voice permissions and offline mode. **Status: Partly implemented (chat UI and Edge Function call); catalogue retrieval, voice and live service configuration need verification.**

### 14. Storage and Performance
- **Purpose:** scale to large catalogues and media without harming battery or device storage.
- **Screens:** Settings > Storage; background download manager.
- **Interaction:** inspect usage, clear selected cache, pause/resume/cancel downloads.
- **Data:** indexed local database, content versions, checksums, download queue and cache metadata.
- **Offline:** local catalogue, favorites and playlists remain usable; cache clearing must not remove user-owned records.
- **Errors:** low storage, checksum mismatch, interrupted transfer and database migration failures recover safely.
- **Tests:** large-catalogue search latency, low storage, interrupted/resumed downloads, duplicate prevention, checksum and migration rollback. **Status: Pending.**

### 15. Security
- **Purpose:** protect accounts, private data and remote content.
- **Screens:** account/security and privacy settings.
- **Interaction:** session review/sign-out, account deletion, privacy controls and backup export.
- **Data:** secure session storage, owner-scoped cloud rows, validated remote payloads, audit-safe deletion state.
- **Offline:** local data remains protected; queued deletion/sync operations complete safely when reconnected.
- **Errors:** auth expiry, provider outage and failed deletion must not falsely report success.
- **Tests:** RLS ownership, secret scanning, auth rate limits, session expiry, deletion workflow, malformed remote payload and backup encryption. **Status: Partly implemented; security review and full lifecycle tests pending.**

### 16. Content Quality Assurance
- **Purpose:** prevent incomplete, duplicated or mislabelled hymns reaching users.
- **Screens:** internal build/CI validation report; no user-facing Admin area.
- **Interaction:** automated validation on every content change; quarantine invalid records from release bundles.
- **Data:** schema version, unique IDs, original number, language, verses/chorus, metadata provenance and rights.
- **Offline:** validated bundle is available offline; updates are atomic.
- **Errors:** invalid records fail validation with actionable diagnostics; no partial overwrite of good catalogue.
- **Tests:** duplicate IDs, repeated numbers, missing verses, malformed Unicode, invalid language, incomplete chorus and mismatched audio. **Status: Pending automated CI validator.**

### 17. Android Integration
- **Purpose:** native lifecycle, accessibility and media behaviour.
- **Screens:** system notification/lock screen, share sheet and app screens.
- **Interaction:** MediaSession controls, foreground playback service, Android shares, download notifications, system theme, audio focus and lifecycle restoration.
- **Data:** media session state, notification channel settings, share payload and persisted app state.
- **Offline:** local media and native share payloads remain usable without network.
- **Errors:** service restrictions, permission denial, process death and audio-focus changes recover gracefully.
- **Tests:** supported Android API matrix, process death, background restrictions, notification permission, lock screen, share targets and audio focus. **Status: Pending; manifest currently declares foreground media permissions but a verified media service is not present.**

### 18. Product Quality
- **Purpose:** release a dependable, polished application.
- **Screens:** all screens and CI/release pipeline.
- **Interaction:** consistent loading/empty/error states; no dead controls; no forced registration for reading.
- **Data:** migration-safe user data, crash reports only with privacy controls, test fixtures separated from production content.
- **Offline:** all promised offline actions tested with airplane mode.
- **Errors:** every failure has a safe retry or recovery path; no data loss.
- **Tests:** unit, UI, integration, accessibility, offline, performance, security and multi-device regression suites; verify signed APK and upgrade installation.
- **Status: Pending ongoing QA; build success alone is not proof of all product behaviour.**

## Current repository baseline (verified from source inspection)
- Package: `org.lrpm.hymnal`; Kotlin/Compose.
- Media3 ExoPlayer and MediaSession dependencies are present in Gradle, but the current Player screen uses Android TextToSpeech. TTS is spoken lyric reading, not music playback.
- Android manifest currently declares foreground media-playback permissions but does not declare a verified media playback service.
- Current local worship sets store hymn IDs; full queue editing and playback are not yet implemented.
- Current bundled hymn loader snapshot: English 12, Twi 1, Ewe 0, Ga 0. These collections are incomplete.
- Supabase auth/PostgREST and GIDEON Edge Function call exist in source; Resend SMTP/provider configuration and production email delivery are not verified.
- Do not claim Media3, background playback, lock-screen controls, Resend delivery, full catalogue, voice AI or cloud playlist sync is working until independently tested.

## Recommended implementation order
1. Build a proper Media3 playback service and MediaSession using approved test recordings; keep TTS clearly separate.
2. Build local queue, persistent playback state and worship-session data model.
3. Implement Hymn Learning Academy using verified local lyrics.
4. Implement content validation CI and fix catalogue schema/provenance.
5. Add image creator with complete multi-page rendering.
6. Add practice sessions and local learning progress.
7. Add advanced offline search and voice input.
8. Add GIDEON catalogue retrieval and verify server configuration.
9. Complete account/cloud sync, Resend delivery and privacy/security testing.
10. Complete accessibility, reminders and multi-device release verification.

## Release gate
A feature is marked **Tested and verified** only when its test evidence is recorded (test name, Android/API target, result and build/commit). A successful compile does not establish playback, content completeness, service configuration or production readiness.
