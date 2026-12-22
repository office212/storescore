"""
How surprising are the notes to a model that has read a few hundred thousand human-made MIDI files?
The Anticipatory Music Transformer (Stanford CRFM, Apache 2.0) predicts each note from all notes before it. We hand it our score, not our sound,
and ask only about pitch: given when, how long and on which instrument, how many bits does the pitch cost. Wrong and aimless notes cost many.
It thinks in twelve notes per octave, so quarter tones are rounded and its view of maqam is a poor one.
"""
import hashlib, os
from pathlib import Path
import numpy as np
from models import CACHE

REPO, REV = "stanford-crfm/music-small-800k", "fa800530aa1126dd6b58b38f3bdb8fcec9c9d4f5"
# Token layout of its vocabulary: arrival time (10 ms), duration (10 ms), instrument * 128 + pitch.
DUR, NOTE = 10000, 11000
AUTOREGRESS = 2 * (NOTE + 128 * 129) + 2
CHUNK, WARMUP = 340, 24
KITS = {"DRUMS", "PERC"}
# Nearest General MIDI sound; only a hint to the model of what a part does.
GM = [("bass", 32), ("piano", 0), ("rhodes", 4), ("wurli", 4), ("organ", 19), ("accordion", 21), ("harpsichord", 6), ("celesta", 8), ("music_box", 10), ("vibra", 11),
      ("marimba", 12), ("xylo", 13), ("bell", 14), ("santur", 15), ("qanun", 15), ("electric", 27), ("jazz_guitar", 26), ("steel", 25), ("guitar", 24), ("oud", 24), ("ukulele", 24),
      ("mandolin", 25), ("banjo", 105), ("harp", 46), ("pizz", 45), ("ensemble", 48), ("strings", 48), ("cello", 42), ("viola", 41), ("violin", 40), ("kemenche", 40), ("choir", 52), ("clarinet", 71),
      ("flute", 73), ("ney", 73), ("whistle", 78), ("recorder", 74), ("oboe", 68), ("bassoon", 70), ("sax", 66), ("trumpet", 56), ("trombone", 57), ("horn", 60), ("brass", 61), ("pad", 89), ("kora", 108), ("kalimba", 108)]


def read_score(tsv):
    """[(role, start, seconds, pitch, velocity)], {role: instrument}, header lines."""
    ev, inst, head = [], {}, []
    for line in Path(tsv).read_text().splitlines():
        f = line.split("\t")
        if line.startswith("#"):
            head.append(f)
            if f[0] == "#part": inst[f[1]] = f[2]
        elif len(f) == 5:
            ev.append((f[0], float(f[1]), float(f[2]), float(f[3]), float(f[4])))
    return sorted(ev, key=lambda e: e[1]), inst, head


def gm(name):
    return next((n for k, n in GM if k in name), 0)


class NoteModel:
    def __init__(self):
        self.m = None

    def bits(self, ev, inst):
        """Bits per note for the pitch of every tuned note, NaN where the model had too little to go on."""
        import torch
        torch.set_num_threads(int(os.environ.get("LISTEN_THREADS", "2")))
        ev = [e for e in ev if e[0] not in KITS]
        out = np.full(len(ev), np.nan)
        if len(ev) <= WARMUP: return ev, out
        h = hashlib.sha256(repr(("n1", REV, [(e[0], round(e[1], 3), round(e[2], 3), round(e[3])) for e in ev], sorted(inst.items()))).encode()).hexdigest()[:32]
        key = CACHE / f"notes-{h}.npy"
        if key.exists(): return ev, np.load(key)
        if self.m is None:
            from transformers import GPT2LMHeadModel
            self.m = GPT2LMHeadModel.from_pretrained(REPO, revision=REV).eval()
        i = 0
        while i < len(ev) - WARMUP:
            part = ev[i:i + CHUNK]; t0 = part[0][1]; ids = [AUTOREGRESS]
            part = [e for e in part if e[1] - t0 < 99]
            for r, t, d, p, _ in part:
                ids += [int(round((t - t0) * 100)), DUR + min(999, max(1, int(round(d * 100)))), NOTE + 128 * gm(inst.get(r, "")) + int(np.clip(np.floor(p + 0.5), 0, 127))]
            with torch.inference_mode():
                logits = self.m(torch.tensor([ids])).logits[0]
            for k in range(len(part)):
                pos = 3 + 3 * k; tok = ids[pos]; base = tok - (tok - NOTE) % 128
                lp = torch.log_softmax(logits[pos - 1, base:base + 128], -1)
                if (k >= WARMUP or i == 0 and k >= 8) and np.isnan(out[i + k]): out[i + k] = -lp[tok - base].item() / np.log(2)
            i += max(1, len(part) - WARMUP)
        CACHE.mkdir(parents=True, exist_ok=True); np.save(key, out)
        return ev, out

    def score(self, tsv):
        """Bits per pitch: of the lead heard alone, of the lead with everything around it, of all tuned parts together."""
        ev, inst, _ = read_score(tsv)
        mean = lambda x: float(np.nanmean(x)) if np.isfinite(x).sum() >= 8 else float("nan")
        _, solo = self.bits([e for e in ev if e[0] == "LEAD"], {"LEAD": inst.get("LEAD", "")})
        ev, b = self.bits(ev, inst)
        lead = np.array([e[0] == "LEAD" for e in ev], bool)
        return {"notes_solo": mean(solo), "notes_lead": mean(b[lead]) if len(ev) else float("nan"), "notes_all": mean(b)}
