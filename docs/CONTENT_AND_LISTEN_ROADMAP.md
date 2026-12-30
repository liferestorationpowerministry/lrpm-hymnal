# LRPM HYMNAL — Hymn repositories and Listen audio

## Repository inventory

The current app keeps lyrics in four independent bundled JSON files. Current bundled counts: English 635, Twi 1, Ewe 0, Ga 0. English and Twi entries carry LRPM-assigned numbers and identifiers; Ewe and Ga remain empty until rights-cleared texts are added. Source discovery is not the same as permission to redistribute.

See `content/hymn-repositories.json` for source counts and rights status, and `app/src/main/assets/listen/english-midi-catalog.json` for the 507 English public-domain-labelled MIDI entries.

## LRPM hymn pack identifiers and tags

- Each hymn receives an LRPM collection number, starting at 1 independently within each language.
- The stable identifier format is `LRPM.HYMN.{LANG}.{NUMBER}`; examples: `LRPM.HYMN.EN.001`, `LRPM.HYMN.TW.001`.
- The identifier is assigned by LRPM and is never copied from the source hymnal's number, code, or repository ID.
- The `lrpmTags` array contains LRPM-controlled theme tags in the form `LRPM.THEME.{THEME}`. Source-book classifications are not reused as LRPM tags.
- Original source hymn numbers, when useful, are stored separately as provenance metadata and are not the LRPM hymn number.
- Author, composer, tune, year, meter, Scripture, translator, and history are metadata for the bottom of the opened hymn; they must not be mixed into the title or lyric body.

## Listen matching rules

1. Every audio record must have a stable hymn ID and a source record.
2. English MIDI records in the catalogue are tied to the exact WorshipCommons song ID and title.
3. A Twi, Ewe or Ga hymn may reuse a tune only after its tune name, meter and relationship to the original hymn are confirmed from a trustworthy source.
4. Never select audio by approximate title alone.
5. Never substitute speech, a random instrumental, or a different hymn's recording.
6. MIDI files are note/event data, not ready-made MP3 recordings. The Android app needs a native SoundFont/MIDI engine, a licensed SoundFont, and a proper foreground playback service before the Listen button can play them.
7. Instrument choice must be applied to the MIDI synthesizer's program/instrument selection; tempo and key changes must affect the actual playback, not only the settings display.
8. Lyrics stay bundled and available offline. Audio may be streamed or downloaded with user-controlled Wi-Fi/mobile-data settings.

## Rights gate

- WorshipCommons labels its PD material as public domain in the United States on a best-effort basis; it warns that other countries may differ. Check Ghana rights before bundling or redistributing any track or lyric.
- The Rejnac Twi repository has an MIT licence file, but the underlying translations and hymnal source rights still need explicit verification.
- The official Ewe hymnal identifies itself as © 2026 Ghana Volta Mission; the English hymn text and tunes are © 1985 Review & Herald. Obtain written permission before copying.
- A 695-hymn Ga Lala Wolo edition is documented as published in 2019; no permission to redistribute its contents has been established here.
- Do not scrape or package the official Ewe website's audio as if it were an instrumental recording or freely licensed.

## Next engineering steps

- Integrate a native MIDI/SoundFont engine with a redistributable SoundFont and confirm its Android ABI/build compatibility.
- Download MIDI tracks on demand, verify HTTP response, file signature, size and checksum, and cache only after a user chooses download.
- Build a matching table for Twi/Ewe/Ga using verified tune names and meter.
- Add foreground Media3/MediaSession controls, seek/progress, pause/resume/stop/cancel, background playback, and the agreed mini-mini player.
- Add lyric line/verse timing only when timing data is actually available; never fake synchronization.
- Expand the four lyric collections only after per-item text, attribution, translation, and rights verification.


## English bulk import and attribution

- 29 English entries have been imported under explicit CC-BY / CC-BY-SA terms. Each record stores its author, source record, licence version and licence URL.
- 518 additional catalogue entries are labelled public domain in the United States only. That label is not Ghana clearance, so they are not bulk imported until rights are checked.
- 49 WorshipCommons License entries grant defined Worship Use, not a blanket licence for unrestricted public QR-page or app redistribution; they are not included in this import.
- LRPM does not claim ownership of third-party hymn texts, translations, music or arrangements. Per-hymn attribution and licence information must remain visible.


## English bulk import and rights

The English offline pack now contains 635 entries. The WorshipCommons catalogue contains 518 English records labelled public domain and 29 CC-BY / CC-BY-SA records; many source entries already existed in LRPM's library. This import added 182 new entries after title matching and retained author, source and available licence details. Two records were withheld because their PD labels conflict with known copyright facts: “At Calvary (I Am Free)” (2014) and “Great Is Thy Faithfulness” (Thomas Chisholm died in 1960). Other source PD labels are not Ghana-specific legal clearance. LRPM does not claim ownership of third-party hymn texts, translations, music or arrangements.\n\nAll hymn tags are uppercase. Display numbers are language-local (Hymn No. 001), while machine-readable tags include the language (for example, LRPM.HYMN.EN.001).