"""The outside opinions: two models trained by others on human judgement and on descriptions of music. Nothing here is ours but the plumbing."""
import gc, hashlib, os, subprocess
from pathlib import Path
import numpy as np

HOME = Path(os.environ.get("LISTEN_HOME", "/tmp/claude-0/s/892982780187/scratchpad/ears"))
CACHE = HOME / "cache" / "scores"
os.environ.setdefault("HF_HOME", str(HOME / "cache" / "hf"))
os.environ.setdefault("HF_HUB_OFFLINE", "0" if os.environ.get("LISTEN_ONLINE") else "1")
SR = 48000
WINDOW = 10
AXES = ["CE", "CU", "PC", "PQ"]
AES_REPO, AES_REV = "facebook/audiobox-aesthetics", "9b1dd8e5df9af7216e836a98974fe3b82c56ded6"
# Not laion/larger_clap_music: that conversion gives every text the same vector (a dog and a jazz trio: cosine 0.999).
CLAP_REPO, CLAP_REV = "laion/larger_clap_music_and_speech", "195c3a3e68faebb3e2088b9a79e79b43ddbda76b"
VERSION = b"1"


def load(path, sr=SR, mono=True, start=0, seconds=None):
    """Any audio file as float32 (frames,) or (frames, 2)."""
    cut = ["-ss", str(start)] if start else []
    cut += ["-t", str(seconds)] if seconds else []
    raw = subprocess.run(["ffmpeg", "-v", "error", *cut, "-i", str(path), "-ac", "1" if mono else "2", "-ar", str(sr), "-f", "f32le", "-"],
                         check=True, stdout=subprocess.PIPE).stdout
    x = np.frombuffer(raw, np.float32).copy()
    return x if mono else x.reshape(-1, 2)


def level(x, sr=SR, target=-18.0):
    """Same loudness for everyone: louder must never win by being louder."""
    import pyloudnorm
    lufs = pyloudnorm.Meter(sr).integrated_loudness(x)
    return x if not np.isfinite(lufs) else x * 10 ** ((target - lufs) / 20)


def windows(x):
    n = WINDOW * SR
    w = [x[i:i + n] for i in range(0, max(1, len(x) - n // 2), n)]
    return [np.pad(a, (0, n - len(a))) for a in w]


class Models:
    def __init__(self):
        self.aes = self.clap = None

    def _torch(self):
        import torch
        torch.set_num_threads(int(os.environ.get("LISTEN_THREADS", "2")))
        return torch

    def _aes(self, w):
        torch = self._torch()
        if self.aes is None:
            import torchaudio
            from audiobox_aesthetics.infer import AesPredictor
            from huggingface_hub import hf_hub_download
            import logging; logging.disable(logging.INFO)
            self.aes = AesPredictor(checkpoint_pth=hf_hub_download(AES_REPO, "checkpoint.pt", revision=AES_REV))
            self.resample = torchaudio.transforms.Resample(SR, 16000)
        p = self.aes
        with torch.inference_mode():
            wav = self.resample(torch.from_numpy(np.stack(w)).float())[:, None, :]
            out = self.aes.model({"wav": wav, "mask": torch.ones_like(wav, dtype=torch.bool)})
            return np.stack([p.target_transform[a].inverse(out[a]).float().numpy().reshape(-1) for a in AXES], 1)

    def _clap(self):
        if self.clap is None:
            self._torch()
            from transformers import ClapModel, ClapProcessor
            self.clap = ClapModel.from_pretrained(CLAP_REPO, revision=CLAP_REV).eval()
            self.proc = ClapProcessor.from_pretrained(CLAP_REPO, revision=CLAP_REV)
        return self.clap

    def _embed(self, w):
        import torch
        m = self._clap()
        with torch.inference_mode():
            f = self.proc(audios=list(w), sampling_rate=SR, return_tensors="pt")
            e = m.get_audio_features(**f)
            return torch.nn.functional.normalize(e, dim=-1).numpy()

    def text(self, prompts):
        """Unit text vectors, cached, because loading the model costs more than using it."""
        key = CACHE / ("text-" + hashlib.sha256((VERSION.decode() + CLAP_REV + "\n".join(prompts)).encode()).hexdigest()[:24] + ".npy")
        if key.exists():
            return np.load(key)
        import torch
        m = self._clap()
        with torch.inference_mode():
            e = m.get_text_features(**self.proc(text=prompts, return_tensors="pt", padding=True))
            v = torch.nn.functional.normalize(e, dim=-1).numpy()
            probe = m.get_text_features(**self.proc(text=["a dog barking", "a jazz combo playing"], return_tensors="pt", padding=True))
        if torch.nn.functional.cosine_similarity(probe[0], probe[1], dim=0) > 0.9: raise RuntimeError("this CLAP checkpoint cannot tell texts apart; its scores mean nothing")
        CACHE.mkdir(parents=True, exist_ok=True); np.save(key, v)
        return v

    def _keys(self, path):
        raw = Path(path).read_bytes()
        return [CACHE / (hashlib.sha256(VERSION + rev.encode() + raw).hexdigest()[:32] + ".npy") for rev in (AES_REV, CLAP_REV)]

    def prepare(self, paths):
        """Scores everything not scored yet, all of it with one model before the next is loaded: each takes over 1 GB."""
        keys = {p: self._keys(p) for p in paths}
        for n, (name, run) in enumerate((("aes", self._aes), ("clap", self._embed))):
            todo = [p for p in paths if not keys[p][n].exists()]
            if todo and os.environ.get("LISTEN_CACHED_ONLY"): raise LookupError(f"not scored yet: {todo[0]}")
            for p in todo:
                w = windows(level(load(p)))
                if len(w) > 4: w = w[::2]  # every second window: half the wait, and neighbours agree closely anyway
                CACHE.mkdir(parents=True, exist_ok=True); tmp = keys[p][n].with_suffix(f".{os.getpid()}.tmp.npy")
                np.save(tmp, np.concatenate([run(w[i:i + 3]) for i in range(0, len(w), 3)])); tmp.replace(keys[p][n])
            if len(paths) > 1: self.drop(name)

    def drop(self, name):
        setattr(self, name, None); gc.collect()

    def track(self, path):
        """(aesthetics per window [n,4], CLAP embedding per window [n,512]); cached by content."""
        self.prepare([path])
        return tuple(np.load(k) for k in self._keys(path))
