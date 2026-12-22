"""All scores of a track in one dictionary. Used by judge, validate and the reports alike."""
from pathlib import Path
import numpy as np
from clap_words import ASK, GENRE
from models import AXES, HOME, Models
from notes import NoteModel

GROUP = {"CAFE": "jazz", "RETAIL": "electronic", "SPA": "ambient", "HOTEL": "jazz", "OFFICE": "acoustic", "KIDS": "acoustic", "MIDDLE_EASTERN": "eastern", "HASIDIC": "klezmer",
         "MEDITERRANEAN": "eastern", "JAZZ": "jazz", "CLASSICAL": "classical", "LOFI": "electronic", "ELECTRONIC": "electronic", "ACOUSTIC": "acoustic", "WORLD": "acoustic", "SEASONAL": "classical"}
REFS = HOME / "refs"
with open(Path(__file__).parent / "references.tsv") as t: ARTIST = {f[1]: f[3] for f in (l.split("\t") for l in t)}
AUDIO = {".wav", ".mp3", ".flac", ".ogg", ".m4a"}


def files(d):
    return sorted(p for p in Path(d).rglob("*") if p.suffix.lower() in AUDIO and p.stat().st_size > 1000)


class Ears:
    def __init__(self):
        self.models, self.notes, self._refs = Models(), NoteModel(), None

    def refs(self, build=False):
        """{group: (windows, 512)} from the recordings of real players; the file each window came from alongside. validate builds the store."""
        store = HOME / "refs.npz"
        if build:
            z = {}
            for d in sorted(p for p in REFS.iterdir() if p.is_dir()):
                e = [(f, self.models.track(f)[1]) for f in self.ready(d)]
                z[d.name + ".emb"] = np.concatenate([x for _, x in e]); z[d.name + ".file"] = np.concatenate([[str(f)] * len(x) for f, x in e])
            np.savez(store, **z); self._refs = None
        if self._refs is None:
            z = np.load(store) if store.exists() else {}
            self._refs = {k[:-4]: (z[k], z[k[:-4] + ".file"]) for k in z if k.endswith(".emb")}
        return self._refs

    def ready(self, d):
        """Files of a directory that can be scored; with LISTEN_CACHED_ONLY those already scored, so a check can run while scoring goes on."""
        out = []
        for f in files(d):
            try: self.models.track(f); out.append(f)
            except LookupError: pass
        return out

    def kin(self, emb, group, leave=None):
        """
        Closeness to the nearest real recordings of the genre: mean cosine to the 5 nearest windows, times 100.
        A real recording is compared only with other artists, or a band would be judged by its own album.
        """
        e, names = self.refs()[group]
        if leave is not None:
            who = ARTIST.get(Path(leave).name); e = e[[ARTIST.get(Path(n).name) != who for n in names]]
        return float(np.sort(emb @ e.T, 1)[:, -5:].mean()) * 100

    def words(self, emb):
        out = {}
        for k, (good, bad) in ASK.items():
            t = self.models.text(good + bad); s = emb @ t.T * 100
            out[k] = float((s[:, :len(good)].mean(1) - s[:, len(good):].mean(1)).mean())
        return out

    def genre(self, emb, category):
        keys = list(GENRE); s = emb.mean(0) @ self.models.text([GENRE[k] for k in keys]).T
        return int((s > s[keys.index(category)]).sum()) + 1

    def prepare(self, paths, notes=True):
        """The heavy part for many tracks, one model in memory at a time. track() then only reads the cache."""
        self.models.prepare(paths)
        self.words(np.zeros((1, 512), np.float32)); self.models.text(list(GENRE.values())); self.models.drop("clap")
        if notes:
            for p in paths:
                if p.with_suffix(".tsv").exists(): self.notes.score(p.with_suffix(".tsv"))
            self.notes.m = None

    def track(self, path, category=None, notes=True):
        path = Path(path); category = category or path.name.split("__")[0]
        aes, emb = self.models.track(path)
        out = {a: float(v) for a, v in zip(AXES, aes.mean(0))}
        out |= self.words(emb)
        if GROUP.get(category) in self.refs(): out["kin"] = self.kin(emb, GROUP[category])
        if category in GENRE: out["genre_rank"] = self.genre(emb, category)
        tsv = path.with_suffix(".tsv")
        if notes and tsv.exists(): out |= self.notes.score(tsv)
        return out
