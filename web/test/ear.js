// Stands right in front of the speaker and notes how long it is quiet at most. It lives on the speaker's own thread, so that no busy page can mislead it.
class Ear extends AudioWorkletProcessor {
  constructor() { super(); this.quiet = this.most = 0; this.port.onmessage = () => { this.port.postMessage(Math.round(1000 * Math.max(this.most, this.quiet) / sampleRate)); this.quiet = this.most = 0; }; }
  process([input], [output]) {
    let loud = false;
    for (let k = 0; k < input.length; k++) { const x = input[k]; output[k]?.set(x); for (let i = 0; i < x.length && !loud; i++) loud = Math.abs(x[i]) > .0003; }
    if (loud) { this.most = Math.max(this.most, this.quiet); this.quiet = 0; } else this.quiet += output[0].length;
    return true;
  }
}
registerProcessor('ear', Ear);
