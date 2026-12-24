// Whether the browser composes the same notes as the engine on the JVM. Usage: notes.js <site folder> <style>...
const { launch } = require('./browser.js'), { spawn } = require('child_process'), path = require('path'), jvm = require('./jvm.js');
const [, , folder, ...styles] = process.argv, SECONDS = 150;
(async () => {
  const port = 9500 + process.pid % 400, server = spawn('node', [path.join(__dirname, 'server.js'), folder, port]), b = await launch(); let bad = 0;
  try {
    const p = await b.newPage(); p.on('console', m => console.log('console', m.text().slice(0, 600))); await new Promise(f => setTimeout(f, 300)); await p.goto(`http://127.0.0.1:${port}/test/player.html`);
    await p.waitForFunction(() => window.loaded); await p.evaluate(() => { window.nw = worker(); nw.postMessage(start(false)); });
    for (const style of styles) {
      const [mine, ms] = await p.evaluate(([styleId, durationSec]) => new Promise(ok => { const t = performance.now(); nw.onmessage = e => { const d = JSON.parse(e.data); if (d.type === 'notes') ok([d.text, performance.now() - t]); }; nw.postMessage(JSON.stringify({ type: 'notes', piece: { styleId, seed: 7, durationSec } })); }), [style, SECONDS]);
      const theirs = jvm('notes', style, 7, SECONDS);
      const a = mine.trim().split('\n'), c = theirs.trim().split('\n'); let i = 0; while (i < a.length && a[i] === c[i]) i++;
      if (i === a.length && i === c.length) console.log(`same  ${style}: ${i} lines, ${Math.round(ms)} ms`);
      else { bad++; console.log(`DIFFERENT  ${style} at line ${i} of ${c.length}\n  browser ${a[i]}\n  jvm     ${c[i]}`); }
    }
  } finally { await b.close(); server.kill(); }
  process.exit(bad ? 1 : 0);
})();
