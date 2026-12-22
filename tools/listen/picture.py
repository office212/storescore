"""One page per track for inspection by eye: spectrogram, the written score with true pitches, the lead line close up, loudness, onsets."""
from pathlib import Path
import numpy as np
from models import load
from notes import read_score, KITS

COLOURS = {"LEAD": "#d1495b", "COUNTER": "#edae49", "CHORDS": "#4f86c6", "ARP": "#66a182", "PAD": "#a9b4c2", "BASS": "#2e4057", "DRUMS": "#888888", "PERC": "#888888"}


def name(p):
    p = float(p); n = int(np.floor(p + 0.5)); c = round((p - n) * 100)
    return "C C# D Eb E F F# G Ab A Bb B".split()[n % 12] + str(n // 12 - 1) + (f"{c:+d}" if abs(c) > 8 else "")


def picture(path, out, start=0, seconds=60):
    import librosa, librosa.display, matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    path, sr, hop = Path(path), 22050, 512
    x = load(path, sr, start=start, seconds=seconds); T = len(x) / sr
    fig, ax = plt.subplots(5, 1, figsize=(17, 15), sharex=True, height_ratios=[3, 3, 3, 1.2, 1.2], constrained_layout=True)
    mel = librosa.power_to_db(librosa.feature.melspectrogram(y=x, sr=sr, hop_length=hop, n_mels=160, fmax=11000), ref=np.max, top_db=75)
    librosa.display.specshow(mel, sr=sr, hop_length=hop, x_axis="time", y_axis="mel", fmax=11000, ax=ax[0], cmap="magma"); ax[0].set(xlabel="", ylabel="Hz")
    tsv, title = path.with_suffix(".tsv"), path.stem
    if tsv.exists():
        ev, inst, head = read_score(tsv)
        style = next((h for h in head if h[0] == "#style"), []); title += "   " + " / ".join(style[2:]) + "   " + ", ".join(f"{r.lower()} {i}" for r, i in inst.items())
        tuned = [e for e in ev if e[0] not in KITS and start <= e[1] < start + seconds]
        for r in sorted({e[0] for e in tuned}, key=list(COLOURS)[::-1].index):  # the lead on top
            v = [e for e in tuned if e[0] == r]
            ax[1].hlines([e[3] for e in v], [e[1] - start for e in v], [e[1] + e[2] - start for e in v], color=COLOURS[r], lw=3.5 if r == "LEAD" else 2.5, label=r.lower())
        ax[1].legend(loc="upper right", ncol=6, fontsize=8); ax[1].set_ylabel("all parts, MIDI")
        lead = [e for e in tuned if e[0] == "LEAD"]
        ax[2].hlines([e[3] for e in lead], [e[1] - start for e in lead], [e[1] + e[2] - start for e in lead], color=COLOURS["LEAD"], lw=3)
        if lead:
            ps = sorted({round(e[3] * 10) / 10 for e in lead})
            ps = [p for i, p in enumerate(ps) if not i or p - ps[i - 1] > 0.25]
            ax[2].set_yticks(ps, [name(p) for p in ps], fontsize=8); ax[2].set_ylim(ps[0] - 1, ps[-1] + 1)
        ax[2].set_ylabel("lead as written"); ax[2].grid(axis="y", alpha=.25)
        for h in head:
            if h[0] == "#section" and start <= float(h[1]) < start + seconds:
                for a in ax[1:3]: a.axvline(float(h[1]) - start, color="k", lw=.8, ls="--")
                ax[1].text(float(h[1]) - start, ax[1].get_ylim()[1], " " + h[2], va="top", fontsize=9)
    else:
        f0, voiced, p = librosa.pyin(x, sr=sr, fmin=80, fmax=1600, hop_length=hop, frame_length=2048)
        m = librosa.hz_to_midi(f0); m[p < 0.2] = np.nan
        for a in ax[1:3]: a.plot(librosa.times_like(f0, sr=sr, hop_length=hop), m, ".", ms=2.5, color=COLOURS["LEAD"])
        ax[1].set_ylabel("strongest pitch, MIDI"); ax[2].set_ylabel("same, with note names"); ax[2].grid(axis="y", alpha=.25)
        if np.isfinite(m).any():
            lo, hi = np.nanpercentile(m, [3, 97]); t = np.arange(np.floor(lo) - 1, np.ceil(hi) + 2); ax[2].set_ylim(t[0], t[-1]); ax[2].set_yticks(t, [name(q) for q in t], fontsize=7)
    n = sr // 10; e = np.array([np.sqrt(np.mean(x[i:i + 4 * n] ** 2)) for i in range(0, max(1, len(x) - n), n)])
    ax[3].plot(np.arange(len(e)) / 10, 20 * np.log10(e + 1e-6), color="#2e4057"); ax[3].set_ylabel("level, dB"); ax[3].set_ylim(-60, 0); ax[3].grid(alpha=.25)
    on = librosa.onset.onset_strength(y=x, sr=sr, hop_length=hop); t = librosa.times_like(on, sr=sr, hop_length=hop)
    ax[4].plot(t, on / (on.max() + 1e-9), color="#66a182", lw=.8); ax[4].vlines(librosa.onset.onset_detect(onset_envelope=on, sr=sr, hop_length=hop, units="time"), 0, .15, color="k", lw=.7)
    ax[4].set(ylabel="onsets", xlabel="seconds", xlim=(0, T)); fig.suptitle(title, fontsize=11)
    Path(out).parent.mkdir(parents=True, exist_ok=True); fig.savefig(out, dpi=80); plt.close(fig)
    return out
