// The last step before the speaker: plays finished music. It gets it from the worker, ahead of time: in blocks that are sent here, or through a ring in memory
// that both see. See speaker.mjs for when, and for what stands where in it.
const WRITTEN = 0, PLAYED = 1, FROM = 2, FLUSHES = 3, ON = 4, WORDS = 5, GAIN = 6;

class Line extends AudioWorkletProcessor {
  constructor() {
    super();
    this.on = false; this.hold = false; this.gate = 0; this.level = 1; this.gain = 1; this.sounded = false; this.played = 0; this.flushes = 0; this.told = 0;
    // What is played now: the numbers from [at] to [to] of [music]. After it comes the next block, or what the ring has got meanwhile.
    this.music = null; this.at = 0; this.to = 0; this.blocks = []; this.ring = null; this.words = 0;
    this.port.onmessage = ({ data }) => {
      // From the page itself: silence at once, even when the worker is in the middle of something. Its next word about it counts again.
      if ('hold' in data) this.hold = data.hold;
      else if (data.ring) { this.state = new Int32Array(data.ring, 0, 8); this.gains = new Float32Array(data.ring, 0, 8); this.ring = new Int16Array(data.ring, 32); this.frames = this.ring.length / 2; }
      else { this.out = data.port; this.out.onmessage = m => this.take(m.data); }
    };
  }
  take(d) {
    if (d instanceof Int16Array) this.blocks.push(d);
    else if ('on' in d) this.turn(d.on);
    else if ('gain' in d) this.gain = d.gain;
    else if ('flush' in d) { this.blocks = []; this.forget(0); this.flushes++; }
  }
  turn(on) { this.on = on; this.hold = false; }
  forget(played) { this.played = played; this.at = this.to = 0; this.gate = 0; this.sounded = false; }
  /** Nobody says when something changes in the ring. */
  look() {
    const s = this.state, flushes = Atomics.load(s, FLUSHES), words = Atomics.load(s, WORDS);
    if (flushes !== this.flushes) { this.flushes = flushes; this.forget(Atomics.load(s, FROM)); }
    if (words !== this.words) { this.words = words; this.turn(Atomics.load(s, ON) === 1); }
    this.gain = this.gains[GAIN];
  }
  /** Whether there is more after [to]. The counts in the ring begin anew after half a day; their difference stays right. */
  more() {
    if (!this.ring) { this.music = this.blocks.shift(); this.at = 0; this.to = this.music ? this.music.length : 0; return this.to > 0; }
    const at = this.played & (this.frames - 1), n = Math.min((Atomics.load(this.state, WRITTEN) - this.played) | 0, this.frames - at);
    this.music = this.ring; this.at = 2 * at; this.to = 2 * (at + n); return n > 0;
  }
  process(_, [[left, right]]) {
    if (this.ring) this.look();
    const on = this.on && !this.hold, n = left.length, step = 1 / (sampleRate * (on ? .02 : .1)), to = on ? 1 : 0;
    // From the loudness of the last block to that of this one in a straight line, so that nothing clicks.
    const from = this.level, up = (this.gain - from) / n;
    for (let i = 0; i < n; i++) {
      if (!to && this.gate === 0 || this.at >= this.to && !this.more()) { if (to && this.sounded) this.gate = 0; break; }
      if (this.gate !== to) this.gate = to ? Math.min(1, this.gate + step) : Math.max(0, this.gate - step);
      const g = (from + up * (i + 1)) * this.gate / 32768;
      left[i] = this.music[this.at] * g; if (right) right[i] = this.music[this.at + 1] * g; this.at += 2; this.played++; this.sounded = true;
    }
    this.level = this.gain;
    if (this.ring) Atomics.store(this.state, PLAYED, this.played);
    else if (++this.told % 8 === 0) this.out?.postMessage({ played: this.played, flushes: this.flushes, going: on && (this.at < this.to || this.blocks.length > 0), at: Date.now() });
    return true;
  }
}
registerProcessor('storescore-line', Line);
