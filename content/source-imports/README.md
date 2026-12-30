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


## Review of the other discovered repositories

- [ChurchApps WorshipCommonsContent](https://github.com/ChurchApps/WorshipCommonsContent): song-by-song licences are recorded in each `song.json`. LRPM's current English asset already contains 635 records sourced from this library; 635 normalized titles are unique and the current JSON has no empty lyric fields. The repository's own rights ledger still flags records for Ghana-specific review.
- [Gospel Hymns & Songs](https://github.com/marvinjude/gospel-hymns): 260 JSON records were inspected. No repository licence file was found in the inspected root, so these lyrics were not copied.
- [OpenChristianData](https://github.com/OpenChristianData/open-christian-data): repository code/tooling uses CC BY-NC 4.0, but published texts have per-text terms. No bulk lyric import was made.
- [Hymn Book JSON Data](https://github.com/josmithua/song-data): contains Believers Hymn Book and Sacred Songs for Singing Saints; repository declares AGPL-3.0. No lyrics were imported pending review of source-text rights and distribution obligations.
- [Rejnac compiled-hymnal index](https://github.com/rejnac/compiled-hymnal): useful discovery index, not a separately cleared lyric collection.
- [Rejnac Twi Hymnal](https://github.com/rejnac-foundation/twi-hymnal): audited separately; see `twi-source-audit.json`. No lyrics imported pending permission for the underlying translation.
