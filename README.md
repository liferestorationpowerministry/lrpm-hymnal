# LRPM HYMNAL

Native Kotlin / Jetpack Compose Android hymnal and worship companion for LIFE RESTORATION POWER MINISTRY.

- App name: **LRPM HYMNAL**
- Package: `org.lrpm.hymnal`
- Required bottom navigation: Home, Hymns, GIDEON AI, Profile, Ministry
- Hymn repositories: English, Twi, Ewe, Ga
- Developer credit: GIDEON GALLEY-FIADONU · IT Department
- Brand direction: navy blue, gold and ivory
- Android only; no WebView

## Architecture observed in source

- Kotlin and Jetpack Compose UI.
- Supabase Auth and PostgREST through the Supabase Kotlin client.
- Supabase project: EU West; hymnal-specific tables use owner-based Row Level Security.
- GIDEON AI calls the deployed `lrpm-hymnal-ai` Supabase Edge Function. The OpenAI key is expected as a server-side secret and must never be embedded in the APK.
- Firebase is not a dependency in the current app Gradle configuration.
- Hymn text is loaded from bundled assets for offline reading. The app must never fabricate missing language collections or claim a collection is complete when it is not.

## Verified catalogue snapshot

The current Android loader reads these four JSON assets directly:

| Repository | Entries currently loaded |
|---|---:|
| English | 635 |
| Twi | 1 |
| Ewe | 0 |
| Ga | 0 |
| **Total** | **636** |

These are the current checked-in JSON asset counts (English 635; Twi 1; Ewe 0; Ga 0). They describe repository content, not a device-tested APK count. The English pack includes entries whose source catalogue labels them public domain in the United States; that label is not Ghana-specific legal clearance. Do not claim all 635 are cleared for unrestricted Ghanaian redistribution. Keep each language independent and preserve source, attribution and rights metadata.

## Implemented in the current source

- Fixed five-tab navigation in the required order.
- Separate hymn-language selection within the Hymns experience.
- Search and category/filter browsing for bundled hymns.
- Hymn detail view with verse sections, original number where supplied, LRPM digital ID, author/composer/tune/Scripture/translator/year/source/history metadata when supplied.
- Adjustable lyric text size and line spacing, per-verse bookmarks, copy/share, favourites, local recent-hymn history, persistent recent searches and private hymn notes.
- Optional keep-screen-awake control while reading a hymn; it is automatically released when leaving the reader.
- Local worship-set creation and management, local prayer list and worship-focus timer.
- Android TextToSpeech lyric read-aloud with speech-rate control and a sleep timer. **This is spoken reading, not instrumental music.**
- Guest access and Supabase email/password account flows, password reset, Google sign-in entry point, and one-time Terms acceptance gate.
- Supabase favourites, hymn history and published announcements.
- GIDEON AI chat UI with locally stored conversation history and a deployed Edge Function.
- Branded splash and ministry information.
- App-language selection is restricted to Settings and now requires a separate confirmation dialog before applying the selected preference.

## Implementation and verification status

### Implemented in source; build verification required for each new commit
- The features listed above.
- Explicit language-change confirmation.
- Persistent recent hymn searches (clearable from the search screen).
- Per-verse bookmarks saved locally.
- Reader line-spacing control and optional keep-screen-awake setting.

### Partially implemented / needs further verification
- App-language preference is stored, but full screen-by-screen translation into Twi, Ewe and Ga is not complete.
- Google sign-in requires the provider configuration and OAuth credentials in Supabase.
- GIDEON AI Edge Function is deployed, but the server-side `OPENAI_API_KEY` configuration and live responses must be verified before calling the service production-ready.
- Cloud playlist tables and owner policies exist, but app-side cloud playlist synchronisation is not yet implemented.
- Resend was selected for account email delivery, but the current Android source calls Supabase Auth directly and does not contain a Resend integration. Supabase SMTP/Resend configuration has not been verified.
- Terms acceptance is stored locally; final legal copy and policy review remain to be completed.

### Pending
- Intelligent fuzzy/typo-tolerant search, voice search and cross-language semantic matching.
- A dedicated verse-bookmark library and bookmark sync/backup.
- Complete, verified English, Twi, Ewe and Ga hymn repositories.
- Actual licensed instrumental recordings (piano, keyboard, organ, guitar, violin, flute, strings, brass and other available arrangements).
- Real audio playback, playback progress, background/media-session controls, synchronized lyrics, tempo adjustment, offline audio downloads, download management and cancellation.
- Full playlist editing, reordering, playback and cloud synchronisation.
- Bookmarks distinct from favourites.
- Full interface localisation for all four app languages.
- Light, dark and system theme support throughout every screen.
- GIDEON AI voice input/output and retrieval grounded in the actual hymn catalogue.
- Resend-backed branded verification and password-reset email delivery, including confirmed sending-domain/provider configuration.
- Automated catalogue validation, UI/accessibility testing, security review and release signing.

## Non-negotiable product rules

- Exactly five bottom tabs in the required order.
- No separate Favorites bottom tab.
- No user-facing Admin section.
- No projector, casting or projection mode.
- No long-press-only hymn details.
- App display language can only be changed in Settings and must be confirmed.
- No Firebase branding or WebView-style interface.
- No fake audio, fake hymn data, unverified attributions or unlicensed content.
- Guest users must be clearly identified as guests.
- Preserve offline reading for bundled hymn content.

## Build

GitHub Actions workflow: `.github/workflows/android.yml`

Latest previously verified successful build before the language-confirmation change: run #96, commit `d7499dcca44c8809c55f38fa0e1dd01bf8e934e2`.

The language-confirmation change is committed separately; verify its own Actions run and artifact before distributing that APK.
