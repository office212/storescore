// Every way in which one music turns into another, on a slow line: does the speaker ever fall silent, does the worker stop listening, and is a
// recording ever missed until the moment it is played ("late")? Usage: changes.js <site folder> [delay of the server in ms]
const { launch } = require('./browser.js'), { spawn } = require('child_process'), path = require('path');
// For node and the browser it is always about noon, so that no program of this test runs over midnight.
const hour = new Date().getUTCHours(); process.env.TZ = `Etc/GMT${hour < 12 ? '-' : '+'}${Math.abs(hour - 12)}`;
const folder = process.argv[2], delay = process.argv[3] || '60', wait = ms => new Promise(f => setTimeout(f, ms));
const style = (styleId, seed) => ({ type: 'endless', item: { type: 'style', id: 'x', styleId, seed } }), saved = (id, styleId, seed) => ({ type: 'saved', id, title: styleId, request: { styleId, seed, durationSec: 60 } });
const two = n => String(n).padStart(2, '0'), clock = s => { const d = new Date(Date.now() + s * 1000); return `${two(d.getHours())}:${two(d.getMinutes())}:${two(d.getSeconds())}`; };
// Began ten minutes ago, changes in 80 seconds, ends 100 seconds later. The engine works 90 seconds ahead, so it turns to the next block at once.
const day = () => ({ type: 'day', program: { id: 'd', name: 'Day', closesAt: clock(180), blocks: [
  { id: 'a', start: clock(-600), content: { type: 'item', item: { type: 'style', id: 'a', styleId: 'bossa-cafe', seed: 1 } } }, { id: 'b', start: clock(80), content: { type: 'item', item: { type: 'style', id: 'b', styleId: 'string-quartet_clarinet_staccato', seed: 2 } } }] } });
(async () => {
  const port = 9400 + process.pid % 500, server = spawn('node', [path.join(__dirname, 'server.js'), folder, port, delay], { stdio: 'inherit' }), b = await launch(true); let late = 0, bad = 0;
  try {
    const p = await b.newPage(); p.on('console', m => { if (m.text().startsWith('late')) { late++; if (process.env.LATE) console.log('   ', m.text()); } else console.log('console', m.text().slice(0, 900)); }); p.on('pageerror', e => console.log('error', e.message));
    const open = async session => { await p.goto(`http://127.0.0.1:${port}/test/player.html`); await p.waitForFunction(() => window.loaded); await p.evaluate(s => boot(null, s), session); await p.waitForFunction(() => states.length || log.length, null, { timeout: 20000 }); await p.mouse.click(50, 50); };
    /** Gives a command, waits until [done] says that it took effect, and lets the music go on for a while. */
    const step = async (name, ask, done, seconds = 5, quietBefore = false) => {
      late = 0; const t = Date.now(); await p.evaluate(([a, q]) => { window.before = told.state.state; stood = 0; if (!q) hush(); ask(a); }, [ask, quietBefore]);
      const ok = await p.waitForFunction(done, null, { timeout: 15000, polling: 20 }).then(() => true, () => false), after = Date.now() - t; if (quietBefore) await p.evaluate(() => hush());
      await wait(seconds * 1000); const r = await p.evaluate(() => ({ silence: hush(), stood: Math.round(stood), log: log.splice(0), title: told.state.state.now?.title?.en, status: told.state.state.status }));
      const fine = ok && r.silence < 60 && !late && !r.log.length; if (!fine) bad++;
      console.log(`${fine ? 'ok  ' : 'BAD '} ${name}: ${ok ? `took effect after ${after} ms` : 'NEVER HAPPENED'}, silent for ${r.silence} ms, worker busy for ${r.stood} ms, ${late} late; ${r.status} "${r.title}"${r.log.length ? ' ' + JSON.stringify(r.log) : ''}`);
    };
    await wait(300); await open(); await p.evaluate(() => listen());
    const sounds = () => told.state.state.status === 'PLAYING' && peak() > .002, other = () => told.state.state.now && before.now && told.state.state.now.title.en !== before.now.title.en;
    await step('start', { type: 'play', source: style('bossa-cafe', 7), title: null }, sounds, 6, true);
    await step('other music', { type: 'play', source: style('wedding-joy_two-step', 7), title: null }, other);
    await step('next', { type: 'next' }, other);
    const role = await p.evaluate(() => told.state.state.now.parts.find(x => x.role === 'LEAD')?.role ?? told.state.state.now.parts[0].role);
    await step('another instrument', { type: 'mixer', mixer: { parts: { [role]: { instrumentId: 'oud' } } } }, () => JSON.stringify(told.state.state.now?.parts).includes('"oud"'));
    await step('short pieces in a row', { type: 'play', source: { type: 'playlist', playlist: { id: 'p', name: 'p', items: [saved('1', 'bossa-cafe', 3), saved('2', 'gulf-evening_qanun_in-rast', 4), saved('3', 'wedding-joy_two-step', 5)] } }, title: null }, other, 8);
    await step('a day, joined in the middle', { type: 'play', source: day(), title: null }, other, 8);
    await step('next in the day', { type: 'next' }, other);
    await step('a fader', { type: 'mixer', mixer: { parts: { LEAD: { volume: 0.4 } } } }, () => told.state.state.mixer.parts.LEAD?.volume === 0.4, 3);
    await p.evaluate(() => ask({ type: 'stop' })); await wait(1500);
    await step('continue the day', { type: 'resume' }, sounds, 5, true);
    await p.evaluate(s => ask({ type: 'play', source: s, title: null }), style('string-quartet_clarinet_staccato', 9)); await wait(9000); const session = await p.evaluate(() => told.session.text);
    await open(session); await p.evaluate(() => listen()); await step('continue after opening the page again', { type: 'resume' }, sounds, 5, true);
    // A shop that opens in some seconds.
    await p.evaluate(s => ask({ type: 'play', source: s, title: null }), { type: 'day', program: { id: 'e', name: 'Early', closesAt: clock(600), blocks: [{ id: 'a', start: clock(12), content: { type: 'item', item: { type: 'style', id: 'a', styleId: 'bossa-cafe', seed: 4 } } }] } });
    await p.waitForFunction(() => told.state.state.status === 'WAITING', null, { timeout: 5000 }).catch(() => console.log('does not wait'));
    await step('opening time', { type: 'volume', volume: 1 }, sounds, 4, true);
    // Files: a list, and the rest of a day with a change of block in it.
    for (const [name, source] of [['a list as a file', { type: 'playlist', playlist: { id: 'p', name: 'p', items: [saved('1', 'bossa-cafe', 13), saved('2', 'gulf-evening_qanun_in-rast', 14), saved('3', 'wedding-joy_two-step', 15)] } }],
      ['a day as a file', { type: 'day', program: { id: 'd', name: 'Day', closesAt: '09:05', blocks: [{ id: 'a', start: '09:00', content: day().program.blocks[0].content }, { id: 'b', start: '09:02:30', content: day().program.blocks[1].content }] } }]]) {
      late = 0; const t = Date.now(); const r = await p.evaluate(source => new Promise(ok => {
        const w = worker(); w.onmessage = e => { const d = JSON.parse(e.data); if (['files', 'failed', 'problem'].includes(d.type)) { w.terminate(); ok(d); } }; w.postMessage(start(false));
        w.postMessage(JSON.stringify({ type: 'export', target: { piece: null, source, name: 'x', date: '2026-05-04' }, mp3: true, certificate: false, music: true, hebrew: false, firstHour: '%1$s', part: '%1$s %2$d %3$d', free: 1e9 }));
      }), source);
      const fine = r.type === 'files' && !late; if (!fine) bad++; console.log(`${fine ? 'ok  ' : 'BAD '} ${name}: ${r.type} after ${Date.now() - t} ms, ${late} late ${r.type === 'files' ? r.files.map(f => f.name) : JSON.stringify(r).slice(0, 300)}`);
    }
  } catch (e) { console.log(e.message.slice(0, 600)); bad++; } finally { await b.close(); server.kill(); }
  process.exit(bad ? 1 : 0);
})();
