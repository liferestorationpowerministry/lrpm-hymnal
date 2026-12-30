# LRPM HYMNAL — Offline hymn content

The four bundled catalogue files are stored in `app/src/main/assets/hymns/`:

- `en.json` — English
- `twi.json` — Twi
- `ewe.json` — Ewe
- `ga.json` — Ga

Each file is packaged inside the APK, so approved content can be read without an internet connection.

## Entry format

```json
{
  "language": "English",
  "hymns": [
    {
      "id": "stable-unique-id",
      "title": "Hymn title",
      "firstLine": "Opening line",
      "category": "Worship",
      "author": "Author, if verified",
      "composer": "Composer, if verified",
      "year": "Year, if verified",
      "verses": ["Verse one...", "Verse two..."],
      "source": "Approved source and permission record"
    }
  ]
}
```

Do not invent authors, composers, dates, translators, or sources. Each language has its own collection; do not substitute a hymn from another language.

## Content rights gate

A translation has its own copyright status separate from the original text and tune. Only add a hymn when LRPM owns the material, has written permission/licence for offline digital distribution, or the exact text/translation/tune/arrangement has been verified as public domain under the applicable law. Record the source and permission basis in the entry.

The existing Ghanaian-language hymnal translations are historically documented, but their existence online is not permission to reproduce them. The Twi, Ewe and Ga collections remain empty until approved source texts or permissions are supplied. This protects LRPM and the hymn writers.
