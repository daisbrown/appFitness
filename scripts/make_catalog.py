#!/usr/bin/env python3
"""Copy the listed RepDB exercises into the app assets.

Usage: python3 -I scripts/make_catalog.py _refs/exercise-dataset app/src/main/assets/exercises
Reads machines.json next to this repo's root. Run it again after you change the list.
"""
import json
import shutil
import sys
from pathlib import Path

SV = {
    "walking": "Promenad",
    "incline-treadmill-walk": "Löpband, gång i lutning",
    "treadmill-running": "Löpband, löpning",
    "leg-press": "Benpress",
    "leg-extension": "Benspark",
    "seated-leg-curl": "Sittande lårcurl",
    "lat-pulldown": "Latsdrag",
    "machine-shoulder-press": "Axelpress i maskin",
    "machine-seated-crunch": "Sittande crunches i maskin",
}

src, out = Path(sys.argv[1]), Path(sys.argv[2])
ids = json.loads((Path(__file__).resolve().parent.parent / "machines.json").read_text())
data = {e["id"]: e for e in json.loads((src / "exercises.json").read_text())["exercises"]}
(out / "img").mkdir(parents=True, exist_ok=True)
catalog, size = [], 0
for i in ids:
    e = data[i]  # KeyError: the ID list and the pinned data do not agree
    images = []
    flat = e["images"].get("flat") or {}
    for pose in ("main", "start", "peak"):
        if pose in flat:
            name = Path(flat[pose]).name
            shutil.copyfile(src / flat[pose], out / "img" / name)
            images.append(name)
            size += (out / "img" / name).stat().st_size
    catalog.append({
        "id": i,
        "nameEn": e["name_en"],
        "nameSv": SV.get(i),
        "category": e["category"],
        "bodyPart": e["body_part"],
        "equipment": e.get("equipment"),
        "met": e["met"],
        "images": images,
        "instructionsEn": e["instructions_en"],
        "tipsEn": e.get("tips_en"),
    })
(out / "catalog.json").write_text(json.dumps(catalog, ensure_ascii=False), encoding="utf-8")
missing = [c["id"] for c in catalog if not c["images"]]
print(f"{len(catalog)} exercises, {sum(len(c['images']) for c in catalog)} images, {size / 1e6:.1f} MB, without image: {missing}")
