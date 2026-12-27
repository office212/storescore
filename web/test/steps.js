// The player alone, without the screens: opens it in a browser on a slow line, gives it commands, and listens. For changes.js and place.js, which are called
// with <site folder> [delay of the server in ms].
const { launch, name: BROWSER } = require('./browser.js'), { spawn } = require('child_process'), path = require('path'), fs = require('fs');
// For the browser it is always about noon. Safari asks only the system, so its own clock counts, and a program may run over midnight there.
const hour = new Date().getUTCHours(); process.env.TZ = `Etc/GMT${hour < 12 ? '-' : '+'}${Math.abs(hour - 12)}`;
const wait = ms => new Promise(f => setTimeout(f, ms));
const style = (styleId, seed) => ({ type: 'endless', item: { type: 'style', id: 'x', styleId, seed } }), saved = (id, styleId, seed) => ({ type: 'saved', id, title: styleId, request: { styleId, seed, durationSec: 60 } });
let zone = 0; const clock = s => new Date(Date.now() - zone * 60000 + s * 1000).toISOString().slice(11, 19);
/** Whether [s] seconds from now is on the day after the one [from] seconds from now. */
const next = (from, s) => clock(s) < clock(from);
// Began ten minutes ago, changes in 80 seconds, ends 100 seconds later. The engine works 90 seconds ahead, so it turns to the next block at once.
const day = () => ({ type: 'day', program: { id: 'd', name: 'Day', closesAt: clock(180), closesNextDay: next(-600, 180), blocks: [
  { id: 'a', start: clock(-600), content: { type: 'item', item: { type: 'style', id: 'a', styleId: 'bossa-cafe', seed: 1 } } }, { id: 'b', start: clock(80), nextDay: next(-600, 80), content: { type: 'item', item: { type: 'style', id: 'b', styleId: 'string-quartet_clarinet_staccato', seed: 2 } } }] } });
// These run in the page.
const sounds = () => told.state.state.status === 'PLAYING' && peak() > .002, other = () => told.state.state.now && before.now && told.state.state.now.title.en !== before.now.title.en;

module.exports = async test => {
  const folder = process.argv[2], delay = process.argv[3] || '60', port = 9400 + process.pid % 500, url = `http://127.0.0.1:${port}/`;
  const server = spawn('node', [path.join(__dirname, 'server.js'), folder, port, delay], { stdio: 'inherit' }), b = await launch(true); let bad = 0;
  const check = (ok, what) => { if (!ok) bad++; console.log(`${ok ? 'ok  ' : 'BAD '} ${what}`); return ok; };
  try {
    const p = await b.newPage(); p.on('console', m => { if (!m.text().startsWith('late')) console.log('console', m.text().slice(0, 900)); }); p.on('pageerror', e => console.log('error', e.message));
    /** [fresh]: as if nobody had ever been here. */
    const open = async (session, fresh) => { await p.goto(url + 'test/player.html'); await p.waitForFunction(() => window.loaded); if (fresh) await p.evaluate(() => forget()); await p.evaluate(s => boot(null, s), session); await p.waitForFunction(() => states.length || log.length, null, { timeout: 20000 });
      for (let n = 1; n < 6; n++) {
        await p.mouse.click(200, 300); if (await p.waitForFunction(() => ctx.state === 'running', null, { timeout: 3000 }).then(() => true, () => false)) return;
        console.log(`touch ${n} brings no sound: ${await p.evaluate(() => ctx.state + ', felt: ' + felt.join(' '))}`);
      }
      if (fs.existsSync('pictures')) fs.writeFileSync('pictures/9-no-sound.png', await p.screenshot());
    };
    /**
     * Gives a command, or several with milliseconds between them, waits until [done] says that it took effect, [within] milliseconds at most, and lets the
     * music go on for a while. [quietBefore]: before that nothing need be heard.
     */
    const step = async (name, ask, done, seconds = 5, quietBefore = false, within = 15000) => {
      const t = Date.now(); await p.evaluate(async ([a, q]) => { window.before = told.state.state; stood = 0; late.length = mixers.length = states.length = 0; if (!q) await hush(); for (const x of a) if (x > 0) await new Promise(f => setTimeout(f, x)); else window.ask(x); }, [[ask].flat(), quietBefore]);
      const ok = await p.waitForFunction(done, null, { timeout: within, polling: 20 }).then(() => true, () => false), after = Date.now() - t; if (quietBefore) await p.evaluate(() => hush());
      await wait(seconds * 1000); const r = await p.evaluate(async () => ({ silence: await hush(), stood: Math.round(stood), late: late.length, missed: late.join(', '), first: states.find(x => x[2] && x[2] !== before.now?.title?.en)?.[3], log: log.splice(0), title: told.state.state.now?.title?.en, status: told.state.state.status }));
      // New music fades in for some seconds before it counts as what is heard. If it is told from its first note on, it has started over. Not so after two
      // commands in a row: then there is little of the old music left to fade in over.
      const over = done === other && !Array.isArray(ask) && r.first < 2000, fine = ok && r.silence < 60 && !r.late && !r.log.length && !over;
      return check(fine, `${name}: ${ok ? `took effect after ${after} ms` : 'NEVER HAPPENED'}, silent for ${r.silence} ms, worker busy for ${r.stood} ms, ${r.late} late${r.late ? ` (${r.missed})` : ''}${over ? ', STARTED OVER' : ''}; ${r.status} "${r.title}"${r.log.length ? ' ' + JSON.stringify(r.log) : ''}`);
    };
    /** The recordings go away, and come back. */
    const packs = on => fetch(url + (on ? 'on' : 'off')), serve = what => fetch(url + what);
    await wait(300); await open(); zone = await p.evaluate(() => new Date().getTimezoneOffset());
    await test({ p, open, step, check, wait, packs, serve, style, saved, day, clock, next, sounds, other, BROWSER });
  } catch (e) { check(false, e.message.slice(0, 600)); } finally { await b.close(); server.kill(); }
  process.exit(bad ? 1 : 0);
};
