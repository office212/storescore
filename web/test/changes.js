// Every way in which one music turns into another, on a slow line: does the speaker ever fall silent, does the worker stop listening, and is a
// recording ever missed until the moment it is played ("late")? Usage: changes.js <site folder> [delay of the server in ms]
require('./steps.js')(async ({ p, open, step, check, wait, style, saved, day, clock, next, sounds, other }) => {
  await step('start', { type: 'play', source: style('bossa-cafe', 7), title: null }, sounds, 6, true);
  await step('other music', { type: 'play', source: style('wedding-joy_two-step', 7), title: null }, other);
  await step('next', { type: 'next' }, other);
  const role = await p.evaluate(() => told.state.state.now.parts.find(x => x.role === 'LEAD')?.role ?? told.state.state.now.parts[0].role);
  await step('another instrument', { type: 'mixer', mixer: { parts: { [role]: { instrumentId: 'oud' } } } }, () => JSON.stringify(told.state.state.now?.parts).includes('"oud"'));
  const shown = await p.evaluate(() => mixers.join()); if (!/^,?oud(,oud)*$/.test(shown)) check(false, 'what was chosen is not shown at once, and for good: ' + shown);
  await step('another instrument for music that nobody hears yet', [{ type: 'play', source: style('wedding-joy_two-step', 8), title: null }, 2500, { type: 'mixer', mixer: { parts: { LEAD: { instrumentId: 'accordion' } } } }],
    () => told.state.state.now && told.state.state.now.title.en !== before.now.title.en && JSON.stringify(told.state.state.now.parts).includes('"accordion"'));
  await step('another instrument, and at once the next piece', [{ type: 'mixer', mixer: { parts: { LEAD: { instrumentId: 'flute' } } } }, { type: 'next' }],
    () => told.state.state.now && told.state.state.now.title.en !== before.now.title.en && JSON.stringify(told.state.state.now.parts).includes('"flute"'));
  // A page that opens a screen does nothing else meanwhile.
  await step('a busy page', { type: 'volume', volume: 1 }, () => { const t = performance.now(); while (performance.now() - t < 1000); return true; }, 3);
  await step('short pieces in a row', { type: 'play', source: { type: 'playlist', playlist: { id: 'p', name: 'p', items: [saved('1', 'bossa-cafe', 3), saved('2', 'gulf-evening_qanun_in-rast', 4), saved('3', 'wedding-joy_two-step', 5)] } }, title: null }, other, 8);
  await step('a day, joined in the middle', { type: 'play', source: day(), title: null }, other, 8);
  await step('next in the day', { type: 'next' }, other);
  await step('a fader', { type: 'mixer', mixer: { parts: { LEAD: { volume: 0.4 } } } }, () => told.state.state.mixer.parts.LEAD?.volume === 0.4, 3);
  await p.evaluate(() => ask({ type: 'stop' })); await wait(1500);
  await step('continue the day', { type: 'resume' }, sounds, 5, true);
  await p.evaluate(s => ask({ type: 'play', source: s, title: null }), style('string-quartet_clarinet_staccato', 9)); await wait(9000); const session = await p.evaluate(() => told.session.text);
  await open(session); await step('continue after opening the page again', { type: 'resume' }, sounds, 5, true);
  // A shop that opens in some seconds, with a program that is changed while it is closed.
  const early = styleId => ({ id: 'e', name: 'Early', closesAt: clock(600), closesNextDay: next(12, 600), blocks: [{ id: 'a', start: clock(12), content: { type: 'item', item: { type: 'style', id: 'a', styleId, seed: 4 } } }] });
  await p.evaluate(s => ask({ type: 'play', source: s, title: null }), { type: 'day', program: early('bossa-cafe') });
  await p.waitForFunction(() => told.state.state.status === 'WAITING', null, { timeout: 5000 }).catch(() => console.log('does not wait'));
  await step('opening time', { type: 'library', library: JSON.stringify({ data: { programs: [early('string-quartet_clarinet_staccato')] } }) }, () => told.state.state.status === 'PLAYING' && peak() > .002 && JSON.stringify(told.state.state.source).includes('string-quartet'), 4, true);
  // Files: a list, and the rest of a day with a change of block in it.
  for (const [name, source] of [['a list as a file', { type: 'playlist', playlist: { id: 'p', name: 'p', items: [saved('1', 'bossa-cafe', 13), saved('2', 'gulf-evening_qanun_in-rast', 14), saved('3', 'wedding-joy_two-step', 15)] } }],
    ['a day as a file', { type: 'day', program: { id: 'd', name: 'Day', closesAt: '09:05', blocks: [{ id: 'a', start: '09:00', content: day().program.blocks[0].content }, { id: 'b', start: '09:02:30', content: day().program.blocks[1].content }] } }]]) {
    const t = Date.now(); await p.evaluate(() => { late.length = 0; }); const r = await p.evaluate(source => new Promise(ok => {
      const w = worker(); w.onmessage = e => { const d = JSON.parse(e.data); if (['files', 'failed', 'problem'].includes(d.type)) { w.terminate(); ok(d); } }; w.postMessage(start(false));
      w.postMessage(JSON.stringify({ type: 'export', target: { piece: null, source, name: 'x', date: '2026-05-04' }, mp3: true, certificate: false, music: true, hebrew: false, firstHour: '%1$s', part: '%1$s %2$d %3$d', free: 1e9 }));
    }), source), late = await p.evaluate(() => late.length);
    check(r.type === 'files' && !late, `${name}: ${r.type} after ${Date.now() - t} ms, ${late} late ${r.type === 'files' ? r.files.map(f => f.name) : JSON.stringify(r).slice(0, 300)}`);
  }
});
