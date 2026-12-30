import json, pathlib, sys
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
        if len(ids) != len(set(ids)): errors.append(f"{filename}: duplicate hymn ids")
        if len(tags) != len(set(tags)): errors.append(f"{filename}: duplicate LRPM tags")
        for index, hymn in enumerate(hymns, 1):
            if not hymn.get("title","").strip(): errors.append(f"{filename} #{index}: missing title")
            if len(hymn.get("lyrics","").strip()) < 40: errors.append(f"{filename} #{index}: missing/incomplete lyrics")
            if not hymn.get("lrpmTag","").startswith(f"LRPM-HYMN-{code}-"): errors.append(f"{filename} #{index}: invalid LRPM tag")
            if not hymn.get("lrpmTags"): errors.append(f"{filename} #{index}: missing LRPM theme tags")
    except Exception as exc:
        errors.append(f"{filename}: {exc}")
if errors:
    print("\n".join(errors)); sys.exit(1)
print("Hymn asset validation passed.")
