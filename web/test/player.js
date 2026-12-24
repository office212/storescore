// The player without the screens, in a real browser: how soon there is sound, whether it ever stops, and how long the worker does not listen.
// Usage: player.js <site folder> [style, or styles with commas for pieces of a minute one after the other] [seconds] [delay of the server in ms]
const { launch } = require('./browser.js'), { spawn } = require('child_process'), path = require('path');
const folder = process.argv[2], style = process.argv[3] || 'bossa-cafe', seconds = +process.argv[4] || 12, delay = process.argv[5] || '40';
(async () => {
  const port = 8100 + Math.floor(process.pid % 800), server = spawn('node', [path.join(__dirname, 'server.js'), folder, port, delay], { stdio: 'inherit' });
  const b = await launch(true);
  try {
    const p = await b.newPage(); p.on('console', m => console.log('console', m.text().slice(0, 1500))); p.on('pageerror', e => console.log('error', e.message));
    await new Promise(f => setTimeout(f, 300)); await p.goto(`http://127.0.0.1:${port}/test/player.html`); await p.waitForFunction(() => window.loaded); await p.evaluate(() => boot());
    await p.waitForFunction(() => states.length || log.length, null, { timeout: 20000 }); await p.waitForTimeout(500);
    const t = await p.evaluate(async style => {
      const t = performance.now(); const items = style.split(',').map((styleId, i) => ({ type: 'saved', id: 'i' + i, title: styleId, request: { styleId, seed: 7, durationSec: 60 } }));
      ask({ type: 'play', source: items.length > 1 ? { type: 'playlist', playlist: { id: 'p', name: 'p', items } } : { type: 'endless', item: { type: 'style', id: 'x', styleId: style, seed: 7 } }, title: null });
      while (peak() < .002 && performance.now() - t < 20000) await new Promise(f => setTimeout(f, 5)); return Math.round(performance.now() - t);
    }, style);
    console.log(style, 'first sound after', t, 'ms'); await p.evaluate(async () => { await hush(); stood = 0; }); await p.waitForTimeout(seconds * 1000);
    console.log(JSON.stringify(await p.evaluate(async () => ({ silence: await hush(), stood: Math.round(stood), log, last: states.at(-1), levels: told.levels?.levels?.slice(0, 4), peak: peak() }))));
    const k = await p.evaluate(async () => { const t = performance.now(); ask({ type: 'pause' }); while (told.state.state.status !== 'PAUSED') await new Promise(f => setTimeout(f, 5)); const said = performance.now() - t; while (peak() > .0005 && performance.now() - t < 5000) await new Promise(f => setTimeout(f, 5)); return [Math.round(said), Math.round(performance.now() - t)]; });
    console.log('pause: told after', k[0], 'ms, silent after', k[1], 'ms');
  } finally { await b.close(); server.kill(); }
})();
