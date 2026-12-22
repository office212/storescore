"""
judge A_DIR B_DIR            compare two sets, one table per category and the worst five tracks of B
judge FILE.wav [FILE ...]    scores of single tracks beside real recordings and the noise of the score
Options: --pictures DIR  one page per track    --only CAT,CAT    --json FILE    --no-notes    --category CAT  (for files not named CATEGORY__style__seed.wav)
"""
import argparse, json, sys
from pathlib import Path
import numpy as np
from models import HOME
from scores import Ears, GROUP, files

# Which way is good. Only scores that passed docs/LISTENING.md; the rest are in --json.
SHOW = [("kin", 1), ("real_vs_synth", 1), ("human", 1), ("CE", 1), ("notes_solo", -1), ("notes_lead", -1)]
TITLE = {"kin": "kinship", "real_vs_synth": "real-synth", "human": "human", "CE": "enjoy", "notes_solo": "tune bits", "notes_lead": "lead bits"}
# Where a score cannot rank real recordings above v0.9.0 it is left out rather than shown (table in docs/LISTENING.md).
BLIND = {"ambient": {"kin", "real_vs_synth", "human", "CE"}, "electronic": {"kin", "real_vs_synth", "human", "CE"}, "klezmer": {"kin"}}


def norms():
    p = HOME / "norms.json"
    return json.loads(p.read_text()) if p.exists() else {}


def sure(d, noise, n):
    """How many standard errors apart, seed noise only: under 2 is nothing, whatever the sign."""
    if not noise or not np.isfinite(d): return "  "
    z = abs(d) / (noise * np.sqrt(2 / max(n, 1)))
    return "**" if z >= 3 else "* " if z >= 2 else "  "


def main():
    p = argparse.ArgumentParser(prog="judge", description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("paths", nargs="+"); p.add_argument("--pictures"); p.add_argument("--only"); p.add_argument("--json"); p.add_argument("--no-notes", action="store_true"); p.add_argument("--category")
    a = p.parse_args(); ears, N = Ears(), norms(); only = set((a.only or "").split(",")) - {""}
    cat = lambda f: a.category or f.name.split("__")[0]
    def score(d):
        r = {}
        for f in files(d) if Path(d).is_dir() else [Path(d)]:
            if only and cat(f) not in only: continue
            v = ears.track(f, cat(f), not a.no_notes)
            r[f] = {k: x for k, x in v.items() if k not in BLIND.get(GROUP.get(cat(f)), ())}
            if a.pictures:
                from picture import picture
                picture(f, Path(a.pictures) / f"{f.parent.name}__{f.stem}.png")
        return r
    num = lambda v, w=9: f"{v:{w}.2f}" if v is not None and np.isfinite(v) else f"{'-':>{w}}"
    noise = lambda k: N.get(k, {}).get("noise", 0)
    two = len(a.paths) == 2 and all(Path(x).is_dir() for x in a.paths)
    todo = [f for x in a.paths for f in (files(x) if Path(x).is_dir() else [Path(x)]) if not only or cat(f) in only]
    if not todo: sys.exit("judge: no audio files found")
    ears.prepare(todo, not a.no_notes)
    sets = [score(x) for x in a.paths]
    if a.json: Path(a.json).write_text(json.dumps([{str(f): v for f, v in s.items()} for s in sets], indent=1))
    if not two:
        print(f"{'':44}" + "".join(f"{TITLE[k]:>11}" for k, _ in SHOW))
        for s in sets:
            for f, v in s.items(): print(f"{f.stem[-43:]:44}" + "".join(num(v.get(k), 11) for k, _ in SHOW))
        for g in sorted({GROUP.get(cat(f)) for s in sets for f in s} - {None}):
            print(f"{'real recordings: ' + g:44}" + "".join(num(N.get(k, {}).get("real", {}).get(g), 11) for k, _ in SHOW))
        print(f"{'noise between seeds':44}" + "".join(num(noise(k), 11) for k, _ in SHOW)); return
    A, B = sets
    print(f"A = {a.paths[0]}\nB = {a.paths[1]}\nEach cell: B, and B minus A. ** three standard errors of seed noise or more, * two; unmarked means no difference shown.\nkinship, real-synth, human, enjoy hear the SOUND, not the notes. bits read the NOTES, lower is less aimless, but a good value proves nothing. None hears a wrong maqam or a stiff groove.\n- = not validated for this genre. See docs/LISTENING.md.\n")
    print(f"{'category':15}{'n':>5}" + "".join(f"{TITLE[k]:>19}" for k, _ in SHOW))
    cats = [c for c in GROUP if any(cat(f) == c for f in B) or any(cat(f) == c for f in A)]
    for c in cats + ["ALL"]:
        x, y = ([v for f, v in s.items() if c == "ALL" or cat(f) == c] for s in (A, B)); n = min(len(x), len(y)); row = f"{c:15}{len(x):>2}/{len(y):<2}"
        for k, _ in SHOW:
            mx, my = (np.array([v.get(k, np.nan) for v in s], float) for s in (x, y)); mx, my = (m[np.isfinite(m)] for m in (mx, my))
            if not len(mx) or not len(my): row += f"{'-':>19}"; continue
            d = my.mean() - mx.mean(); row += f"{my.mean():9.2f}{d:+7.2f} {sure(d, noise(k), n)}"
        print(row)
    print("\nWorst five of B (mean of the scores in units of seed noise, against all of A)")
    def z(v):
        q = [s * (v[k] - np.nanmean([t.get(k, np.nan) for t in A.values()])) / noise(k) for k, s in SHOW if noise(k) and k in v and np.isfinite(v[k])]
        return np.mean(q) if q else 0
    for f, v in sorted(B.items(), key=lambda t: z(t[1]))[:5]: print(f"  {z(v):+5.1f}  {f.stem:44}" + "".join(f" {TITLE[k]} {v.get(k, float('nan')):.2f}" for k, _ in SHOW))


main()
