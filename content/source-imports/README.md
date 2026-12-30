# LRPM Hymn Library Source Curation

This branch contains a source-curation package only. It does not change the app's bundled hymn assets and does not trigger an Android build.

## English candidate import
- Source: [Open Hymnal JSON — Watchman collection](https://github.com/h1rdr3v2/open-hymnal-json)
- Source collection: 300 records.
- Existing LRPM English library checked: 635 records, 635 unique normalized titles.
- 76 Watchman records already have a matching title in LRPM and were excluded.
- 224 additional records remain as candidates.
- Validation: all 224 have at least two non-empty verse sections; no empty verse text; no duplicate normalized titles within the source; no exact lyric duplicates against the current LRPM English library.
- The repository declares an MIT licence. The import retains source attribution and a copy of the MIT notice. Underlying authorship/rights still merit a final review before app distribution.

## Twi audit
See `twi-source-audit.json`. The source contains 770 records, but the audit found 16 records without usable verse text, exact repeated records, and title collisions with different text. The data is not copied into app assets because the source also identifies Rejnac Foundation as copyright holder and the collection derives from an Adventist translation. Obtain written permission before redistributing it in LRPM HYMNAL.

## Ewe and Ga
- Ewe: the official Adventist Ewe Hymnal website lists 333 hymns and carries a Ghana Volta Mission copyright notice. No lyrics are copied here.
- Ga: the 695-hymn Adventist Ga Lala Wolo is documented as a 2019 publication. No lyrics are copied here. An 1896 Ga/Adangme hymnal exists in the University of Ghana repository, but it uses historical orthography and requires careful transcription and verification.

## Import policy
Do not add any candidate to the app's offline assets merely because it is visible online. Retain full verses, choruses, title, source, licence and authorship where available. Keep incomplete records and unresolved title collisions out of the final player library.
