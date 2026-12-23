// Whether the browser makes the same music as the engine on the JVM: the same piece as a WAV from both, compared sample by sample.
const { chromium } = require('playwright'), { spawn, execFileSync } = require('child_process'), path = require('path'), fs = require('fs');
const folder = process.argv[2], work = process.argv[3], styles = process.argv.slice(4), SECONDS = 60, root = path.join(__dirname, '../..');
const text = fs.readFileSync(path.join(work, 'classpath.txt'), 'utf8').trim();
(async () => {
  const port = 8900 + process.pid % 500, server = spawn('node', [path.join(__dirname, 'server.js'), folder, port]), b = await chromium.launch(); let bad = 0;
  try {
    const p = await b.newPage(); p.on('console', m => console.log('console', m.text().slice(0, 800))); await new Promise(f => setTimeout(f, 300));
    for (const style of styles) {
      await p.goto(`http://127.0.0.1:${port}/player.html`);
      const r = await p.evaluate(async ([style, seconds]) => {
        const w = new Worker('worker.mjs', { type: 'module' }), sizes = await (await fetch('packs.json')).json(), t = performance.now(), log = [];
        const file = await new Promise(ok => { w.onmessage = e => { if (typeof e.data !== 'string') return ok(e.data); const d = JSON.parse(e.data); if (d.type === 'problem') { log.push(d.text); if (d.fatal) ok(null); } }; w.postMessage(JSON.stringify({ type: 'start', library: null, session: null, packs: '', sizes, safe: false })); w.postMessage(JSON.stringify({ type: 'file', piece: { styleId: style, seed: 7, durationSec: seconds }, source: null, date: null, name: style + '.wav', mp3: false, title: 'x' })); });
        if (!file) return { log };
        const blob = file.blob ?? await (await (await (await navigator.storage.getDirectory()).getDirectoryHandle('exports')).getFileHandle(file.file)).getFile(), ms = performance.now() - t;
        const u = new Uint8Array(await blob.arrayBuffer()); let s = ''; for (let i = 0; i < u.length; i += 32768) s += String.fromCharCode(...u.subarray(i, i + 32768)); w.terminate(); return { ms, stored: file.stored, wav: btoa(s), log };
      }, [style, SECONDS]);
      if (!r.wav) { console.log(style, 'NO FILE', r.log); bad++; continue; }
      const mine = Buffer.from(r.wav, 'base64'), ref = path.join(work, style + '.wav');
      execFileSync('java', ['-cp', text, 'com.storescore.engine.tools.CliKt', 'file', style, '7', String(SECONDS), ref], { cwd: root, stdio: 'pipe' }); const theirs = fs.readFileSync(ref);
      let most = 0, other = 0; const n = Math.min(mine.length, theirs.length); for (let i = 44; i + 1 < n; i += 2) { const d = Math.abs(mine.readInt16LE(i) - theirs.readInt16LE(i)); if (d) { other++; if (d > most) most = d; } }
      if (process.env.KEEP) fs.writeFileSync(ref.replace('.wav', '-browser.wav'), mine);
      const same = mine.length === theirs.length && most <= 2; if (!same) bad++;
      console.log(`${same ? 'same' : 'DIFFERENT'}  ${style}: ${mine.length} and ${theirs.length} bytes, largest difference ${most} of 32768, ${(200 * other / n).toFixed(3)}% of samples differ; made in ${(r.ms / 1000).toFixed(1)} s${r.stored ? '' : ', in memory'} ${r.log}`);
    }
  } finally { await b.close(); server.kill(); }
  process.exit(bad ? 1 : 0);
})();
