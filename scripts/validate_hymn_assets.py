import json, pathlib, re, sys
root = pathlib.Path("app/src/main/assets/hymns")
expected = {"en": "EN", "twi": "TW", "ewe": "EW", "ga": "GA"}
errors = []
for filename, code in expected.items():
    path = root / f"{filename}.json"
    try:
        doc = json.loads(path.read_text(encoding="utf-8"))
        hymns = doc["hymns"]
        ids = [h.get("id") for h in hymns]
        tags = [h.get("lrpmTag") for h in hymns]
        numbers = [h.get("number") for h in hymns]
        if len(ids) != len(set(ids)): errors.append(f"{filename}: duplicate hymn ids")
        if len(tags) != len(set(tags)): errors.append(f"{filename}: duplicate LRPM tags")
        if len(numbers) != len(set(numbers)): errors.append(f"{filename}: duplicate hymn numbers")
        for index, hymn in enumerate(hymns, 1):
            if not hymn.get("title", "").strip(): errors.append(f"{filename} #{index}: missing title")
            if len(hymn.get("lyrics", "").strip()) < 40: errors.append(f"{filename} #{index}: missing/incomplete lyrics")
            if not re.fullmatch(rf"LRPM\.HYMN\.{code}\.\d{{3,}}", hymn.get("lrpmTag", "")): errors.append(f"{filename} #{index}: invalid uppercase LRPM hymn tag")
            if not hymn.get("lrpmTags"): errors.append(f"{filename} #{index}: missing LRPM theme tags")
            if any(tag != tag.upper() for tag in hymn.get("lrpmTags", [])): errors.append(f"{filename} #{index}: theme tag is not uppercase")
            licence = hymn.get("license") or hymn.get("sourceLicense")
            if licence not in {"CC-BY", "CC-BY-SA", "WC", "PD-GH"}:
                errors.append(f"{filename} #{index}: no territory-appropriate redistribution licence verified")
            source = str(hymn.get("source", "")).lower()
            rights = str(hymn.get("rightsStatus", "")).lower()
            if "rights review pending" in source or "territorial status" in rights or "should be checked" in rights:
                errors.append(f"{filename} #{index}: territorial rights are not cleared for app distribution")
    except Exception as exc:
        errors.append(f"{filename}: {exc}")
if errors:
    print("\n".join(errors)); sys.exit(1)
print("Hymn asset validation passed.")
