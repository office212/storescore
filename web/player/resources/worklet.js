// The last step before the speaker: plays blocks of finished music one after the other. It gets them from the worker, ahead of time.
class Line extends AudioWorkletProcessor {
  constructor() {
    super();
    this.blocks = []; this.at = 0; this.on = false; this.gate = 0; this.level = 1; this.gain = 1; this.played = 0; this.told = 0; this.sounded = false; this.hold = false; this.flushes = 0;
    // From the page itself: silence at once, even when the worker is in the middle of something. Its next word about it counts again.
    this.port.onmessage = e => { if ('hold' in e.data) { this.hold = e.data.hold; return; } const p = e.data.port; p.onmessage = m => this.take(m.data); this.out = p; };
  }
  take(d) {
    if (d instanceof Int16Array) this.blocks.push(d);
    else if ('on' in d) { this.on = d.on; this.hold = false; }
    else if ('gain' in d) this.gain = d.gain;
    else if ('flush' in d) { this.blocks = []; this.at = 0; this.played = 0; this.gate = 0; this.sounded = false; this.flushes++; }
  }
  process(_, [[left, right]]) {
    const on = this.on && !this.hold, n = left.length, step = 1 / (sampleRate * (on ? .02 : .1)), to = on ? 1 : 0;
    // From the loudness of the last block to that of this one in a straight line, so that nothing clicks.
    const from = this.level, up = (this.gain - from) / n;
    for (let i = 0; i < n; i++) {
      const b = this.blocks[0];
      if (!b || !to && this.gate === 0) { if (to && this.sounded) this.gate = 0; break; }
      if (this.gate !== to) this.gate = to ? Math.min(1, this.gate + step) : Math.max(0, this.gate - step);
      const g = (from + up * (i + 1)) * this.gate / 32768;
      left[i] = b[this.at] * g; if (right) right[i] = b[this.at + 1] * g; this.at += 2; this.played++; this.sounded = true;
      if (this.at >= b.length) { this.blocks.shift(); this.at = 0; }
    }
    this.level = this.gain;
    if (++this.told % 8 === 0) this.out?.postMessage({ played: this.played, flushes: this.flushes, going: on && this.blocks.length > 0, at: Date.now() });
    return true;
  }
}
registerProcessor('storescore-line', Line);
