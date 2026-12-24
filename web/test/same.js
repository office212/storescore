// Whether the browser makes the same music as the engine on the JVM: the same piece as a WAV from both, compared sample by sample.
// Usage: same.js <site folder> <style>... With KEEP=<folder> both files stay there.
const { launch } = require('./browser.js'), { spawn } = require('child_process'), path = require('path'), fs = require('fs'), os = require('os'), jvm = require('./jvm.js');
const [, , folder, ...styles] = process.argv, SECONDS = 60, work = path.resolve(process.env.KEEP || fs.mkdtempSync(path.join(os.tmpdir(), 'same-')));
(async () => {
  const port = 8900 + process.pid % 500, server = spawn('node', [path.join(__dirname, 'server.js'), folder, port]), b = await launch(); let bad = 0;
  try {
    const p = await b.newPage(); p.on('console', m => console.log('console', m.text().slice(0, 800))); await new Promise(f => setTimeout(f, 300));
    for (const style of styles) {
      await p.goto(`http://127.0.0.1:${port}/test/player.html`);
      await p.waitForFunction(() => window.loaded); const r = await p.evaluate(async ([style, seconds]) => {
        const w = worker(), t = performance.now(), log = [];
        const at = await new Promise(ok => {
          w.onmessage = e => { const d = JSON.parse(e.data); if (d.type === 'files') ok(d.files[0].at); if (d.type === 'failed') ok(null); if (d.type === 'problem') { log.push(d.text); if (d.fatal) ok(null); } };
          w.postMessage(start(false));
          const piece = { styleId: style, seed: 7, durationSec: seconds };
          w.postMessage(JSON.stringify({ type: 'export', target: { piece, source: null, name: 'x', date: null }, mp3: false, certificate: false, music: true, hebrew: false, firstHour: '', part: '', free: 1e9 }));
        });
        if (!at) return { log };
        const stored = at.startsWith('exports/');
        const blob = stored ? await (await (await (await navigator.storage.getDirectory()).getDirectoryHandle('exports')).getFileHandle(at.slice(8))).getFile() : await (await fetch(at)).blob(), ms = performance.now() - t;
        const u = new Uint8Array(await blob.arrayBuffer()); let s = ''; for (let i = 0; i < u.length; i += 32768) s += String.fromCharCode(...u.subarray(i, i + 32768)); w.terminate(); return { ms, stored, wav: btoa(s), log };
      }, [style, SECONDS]);
      if (!r.wav) { console.log(style, 'NO FILE', r.log); bad++; continue; }
      const mine = Buffer.from(r.wav, 'base64'), ref = path.join(work, style + '.wav');
      jvm('file', style, 7, SECONDS, ref); const theirs = fs.readFileSync(ref);
      let most = 0, other = 0; const n = Math.min(mine.length, theirs.length); for (let i = 44; i + 1 < n; i += 2) { const d = Math.abs(mine.readInt16LE(i) - theirs.readInt16LE(i)); if (d) { other++; if (d > most) most = d; } }
      if (process.env.KEEP) fs.writeFileSync(ref.replace('.wav', '-browser.wav'), mine);
      const same = mine.length === theirs.length && most <= 2; if (!same) bad++;
      console.log(`${same ? 'same' : 'DIFFERENT'}  ${style}: ${mine.length} and ${theirs.length} bytes, largest difference ${most} of 32768, ${(200 * other / n).toFixed(3)}% of samples differ; made in ${(r.ms / 1000).toFixed(1)} s${r.stored ? '' : ', in memory'} ${r.log}`);
    }
  } finally { await b.close(); server.kill(); if (!process.env.KEEP) fs.rmSync(work, { recursive: true, force: true }); }
  process.exit(bad ? 1 : 0);
})();
