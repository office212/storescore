// The way from the player's worker to the speaker: one line for the music, one for samples. The page lays it, and then has nothing more to do with it.

/** What both ends see of a ring, in this order: WRITTEN, PLAYED, FROM, FLUSHES, ON, WORDS, GAIN and a spare, four bytes each; behind it the music. */
const HEAD = 32, FRAMES = { music: 2 ** 18, sample: 2 ** 16 };

/**
 * In Safari everything that one thread tells another passes through the one that draws the page. While that is busy, for half a second when a screen opens,
 * nothing gets to the speaker, and it runs dry. So where a page may share memory between its threads (see apart in open.mjs), the music lies in such memory.
 */
export const lay = async (context, worker, to = context.destination) => {
  const lines = {}; await context.audioWorklet.addModule(new URL('worklet.js', import.meta.url).href);
  for (const name in FRAMES) {
    const n = lines[name] = new AudioWorkletNode(context, 'storescore-line', { numberOfInputs: 0, outputChannelCount: [2] }); n.connect(to);
    if (globalThis.crossOriginIsolated && globalThis.SharedArrayBuffer) { const ring = new SharedArrayBuffer(HEAD + 4 * FRAMES[name]); new Float32Array(ring, 0, 8)[6] = 1; n.port.postMessage({ ring }); worker.postMessage({ name, ring }); }
    else { const c = new MessageChannel(); n.port.postMessage({ port: c.port1 }, [c.port1]); worker.postMessage({ name, port: c.port2 }, [c.port2]); }
  }
  return lines;
};
