import glob, os, sys
import yaml

root = sys.argv[1]
syl = yaml.safe_load(open(f"{root}/templates/syllabus-chapters.yaml"))
files = sorted(glob.glob(f"{root}/*/*/adv-2026-p2-*.yaml"))
problems = []
for f in files:
    q = yaml.safe_load(open(f))
    tag = os.path.basename(f)
    if q["topic"] not in (syl[q["subject"]].get(q["chapter"]) or []):
        problems.append(f"{tag}: topic {q['chapter']}/{q['topic']} not in syllabus")
    for m in q["media"]:
        if not os.path.exists(f"{root}/{m['file']}"):
            problems.append(f"{tag}: missing {m['file']}")
    texts = [q["stem"], q["solution"], q.get("paragraph") or ""] + [o["text"] for o in q.get("options") or []]
    for t in texts:
        if t.replace("$$", "").count("$") % 2:
            problems.append(f"{tag}: unbalanced $ in {t[:40]!r}")
        if t.count("{") != t.count("}"):
            problems.append(f"{tag}: unbalanced braces in {t[:40]!r}")
print(len(files), "files")
print("\n".join(problems) or "no problems")
