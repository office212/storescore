"""
Does each score hear what we need it to hear? Run after any change of model, prompt or reference set.
  validate.py A_DIR BROKEN_DIR      A_DIR: the plain set; BROKEN_DIR/<mode>/: the same pieces damaged on purpose, seeds/: the same styles with other seeds
Prints, per score: real recordings against A (chance that a random real one beats a random A one, per genre group),
A against each damage (share of pieces where A wins, and the mean loss in units of seed noise).
"""
import json, sys
from pathlib import Path
import numpy as np
from models import HOME
from scores import Ears, GROUP, REFS, files

NOTES = '--no-notes' not in sys.argv
LOWER = {"notes_all", "notes_lead", "notes_solo", "genre_rank"}


def auc(real, ours):
    r, o = np.array(real), np.array(ours)
    return float(((r[:, None] > o[None]) + 0.5 * (r[:, None] == o[None])).mean()) if len(r) and len(o) else float("nan")


def main():
    a, broken = Path(sys.argv[1]), Path(sys.argv[2]); ears = Ears(); ears.refs(build=True)
    base = {f.name: ears.track(f, notes=NOTES) for f in ears.ready(a)}
    keys = [k for k in next(iter(base.values()))]
    sign = {k: -1 if k in LOWER else 1 for k in keys}
    by = {}
    for d in [a, broken / "seeds"]:
        for f in ears.ready(d): by.setdefault(f.name.rsplit("__", 1)[0], []).append(ears.track(f, notes=NOTES))
    noise = {k: float(np.sqrt(np.nanmean([np.nanvar([t[k] for t in v], ddof=1) for v in by.values() if len(v) > 1]))) for k in keys}
    real = {}
    for g in sorted(set(GROUP.values())):
        for f in ears.ready(REFS / g):
            aes, emb = ears.models.track(f)
            t = dict(zip(["CE", "CU", "PC", "PQ"], map(float, aes.mean(0)))) | ears.words(emb) | {"kin": ears.kin(emb, g, leave=f)}
            t["old"] = any(w in f.name for w in ("78_", "loc-jukebox", "ElHag", "fma-10399", "fma-13087", "fma-13081")); real.setdefault(g, []).append(t)
    groups = sorted(real)
    print(f"{'score':14}{'noise':>7} | real beats A (new recordings)" + " " * (9 * len(groups) - 27) + "| share of pieces where A beats the damage, (loss / noise)")
    modes = sorted(d.name for d in broken.iterdir() if d.is_dir() and d.name != "seeds")
    print(" " * 21 + " | " + "".join(f"{g[:8]:>9}" for g in groups) + " | " + "".join(f"{m:>15}" for m in modes))
    dam = {m: {f.name: ears.track(f, notes=NOTES) for f in ears.ready(broken / m)} for m in modes}
    norms = {}
    for k in keys:
        row = f"{k:14}{noise[k]:7.2f} | "
        for g in groups:
            r = [t[k] * sign[k] for t in real[g] if not t["old"] and k in t]; o = [v[k] * sign[k] for n, v in base.items() if GROUP[n.split("__")[0]] == g]
            row += f"{auc(r, o):9.2f}" if r else f"{'-':>9}"
        row += " | "
        for m in modes:
            d = np.array([(base[n][k] - v[k]) * sign[k] for n, v in dam[m].items() if n in base]); d = d[np.isfinite(d)]
            row += f"{(d > 0).mean():8.2f} ({d.mean() / noise[k]:4.1f})" if len(d) and noise[k] else f"{'-':>15}"
        print(row)
        norms[k] = {"noise": noise[k], "real": {g: float(np.mean([t[k] for t in real[g] if not t['old']])) for g in groups if k in real[g][0]}}
    (HOME / "norms.json").write_text(json.dumps(norms, indent=1))


main()
