// Whether the browser composes the same notes as the engine on the JVM. Usage: notes.js <folder> <work> <style>...
const { chromium } = require('playwright'), { spawn, execFileSync } = require('child_process'), path = require('path'), fs = require('fs');
const [, , folder, work, ...styles] = process.argv, SECONDS = 150, cp = fs.readFileSync(path.join(work, 'classpath.txt'), 'utf8').trim();
(async () => {
  const port = 9500 + process.pid % 400, server = spawn('node', [path.join(__dirname, 'server.js'), folder, port]), b = await chromium.launch(); let bad = 0;
  try {
    const p = await b.newPage(); p.on('console', m => console.log('console', m.text().slice(0, 600))); await new Promise(f => setTimeout(f, 300)); await p.goto(`http://127.0.0.1:${port}/player.html`);
    await p.evaluate(() => { window.nw = new Worker('worker.mjs', { type: 'module' }); return fetch('packs.json').then(r => r.json()).then(sizes => nw.postMessage(JSON.stringify({ type: 'start', library: null, session: null, packs: '', sizes, safe: false }))); });
    for (const style of styles) {
      const [mine, ms] = await p.evaluate(([styleId, durationSec]) => new Promise(ok => { const t = performance.now(); nw.onmessage = e => { const d = JSON.parse(e.data); if (d.type === 'notes') ok([d.text, performance.now() - t]); }; nw.postMessage(JSON.stringify({ type: 'notes', piece: { styleId, seed: 7, durationSec } })); }), [style, SECONDS]);
      const theirs = execFileSync('java', ['-cp', cp, 'com.storescore.engine.tools.CliKt', 'notes', style, '7', String(SECONDS)], { stdio: ['pipe', 'pipe', 'pipe'], maxBuffer: 1 << 28 }).toString();
      const a = mine.trim().split('\n'), c = theirs.trim().split('\n'); let i = 0; while (i < a.length && a[i] === c[i]) i++;
      if (i === a.length && i === c.length) console.log(`same  ${style}: ${i} lines, ${Math.round(ms)} ms`);
      else { bad++; console.log(`DIFFERENT  ${style} at line ${i} of ${c.length}\n  browser ${a[i]}\n  jvm     ${c[i]}`); }
    }
  } finally { await b.close(); server.kill(); }
  process.exit(bad ? 1 : 0);
})();
