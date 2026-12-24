// Runs in the player's worker before the player. What a worker writes on the console does not get out of Safari, so the page is told as well.
const warn = console.warn;
console.warn = (...a) => { if (a[0] === 'late') postMessage({ late: a.slice(1).join(' ') }); warn.apply(console, a); };
// While something is [broken], whatever asks for recordings fails, and so does every piece of music that needs some.
let broken = false; addEventListener('message', e => { if (e.data?.broken === undefined) return; broken = e.data.broken; e.stopImmediatePropagation(); });
const make = WebAssembly.instantiateStreaming;
WebAssembly.instantiateStreaming = (from, imports) => {
  for (const part of Object.values(imports)) for (const k in part) if (k.includes('player.want_')) { const want = part[k]; part[k] = (...a) => { if (broken) throw new Error('broken by the test'); return want(...a); }; }
  return make.call(WebAssembly, from, imports);
};
