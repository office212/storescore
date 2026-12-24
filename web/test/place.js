// Another place in the piece that is heard, and music that cannot be made for a while: is the speaker ever silent without need, is a recording missed until the
// moment it is played ("late"), does the page ever name another place than the chosen one, and does the music come back by itself?
// Usage: place.js <site folder> [delay of the server in ms]
require('./steps.js')(async ({ p, open, step, check, wait, packs, style, saved, day, clock, sounds, other, BROWSER }) => {
  const place = share => p.evaluate(share => window.place(share), share), plays = id => ({ type: 'mixer', mixer: { parts: { LEAD: { instrumentId: id } } } });
  const play = source => ({ type: 'play', source, title: null }), until = (what, ms = 15000) => p.waitForFunction(what, null, { timeout: ms, polling: 20 }).then(() => true, () => false);
  const here = () => there();
  const moved = async (name, ask, { done = here, seconds = 5, quiet = false, within } = {}) => {
    await step(name, ask, done, seconds, quiet, within); const r = await p.evaluate(() => strayed().slice(0, 3)); if (r.length) check(false, `${name}: another place was told, ${JSON.stringify(r)} instead of ${await p.evaluate(() => goal)}`);
  };
  await step('start', play(style('bossa-cafe', 7)), sounds, 6, true);
  await moved('another place', await place(.6));
  await moved('back to the beginning', await place(0));
  await moved('two places, one right after the other', [await place(.8), 80, await place(.3)]);
  await moved('another instrument, and at once another place', [plays('oud'), await place(.5)], { done: () => there() && JSON.stringify(told.state.state.now.parts).includes('"oud"') });
  await moved('another place, and at once another instrument', [await place(.2), plays('accordion')], { done: () => there() && JSON.stringify(told.state.state.now.parts).includes('"accordion"') });
  await step('another place, and at once the next piece', [await place(.7), { type: 'next' }], other);
  // The old one is still heard and shown, so whoever moves its marker wants to stay.
  await moved('the next piece, and at once another place in the one that is still heard', [{ type: 'next' }, await place(.7)]);

  // While the music pauses only the place moves, and it is kept for the next visit.
  await p.evaluate(() => ask({ type: 'pause' })); await until(() => told.state.state.status === 'PAUSED'); await wait(700);
  const rest = await p.evaluate(async x => {
    late.length = states.length = 0; ask(x); let loudest = 0; for (const t = performance.now(); performance.now() - t < 9000;) { loudest = Math.max(loudest, peak()); await new Promise(f => setTimeout(f, 50)); }
    const s = JSON.parse(told.session.text).data.snapshot; return { loudest, late: late.length, wrong: states.filter(s => s[5] === wish && !(s[1] === 'PAUSED' && Math.abs(s[3] - goal) < 3)).slice(0, 3), told: states.length, saved: s.track?.request.seed === JSON.parse(x).piece.seed && Math.abs(s.positionFrames / 44.1 - goal) < 100 };
  }, await place(.65)); check(rest.loudest < .002 && !rest.late && !rest.wrong.length && rest.told && rest.saved, `another place while the music pauses: ${JSON.stringify(rest)}`);
  const [session, chosenAt] = await p.evaluate(() => [told.session.text, goal]);
  await moved('play from there', { type: 'resume' }, { quiet: true });
  await moved('pause, another place and play in one breath', [{ type: 'pause' }, await place(.3), { type: 'resume' }], { quiet: true });
  // A sample interrupts the music. When it has ended the music goes on at the chosen place.
  await moved('a sample, and another place meanwhile', [{ type: 'style', id: 'gulf-evening_qanun_in-rast' }, 1500, await place(.75), 1500, { type: 'quiet' }], { quiet: true });

  // The next piece is begun 16 seconds before the end of this one, and its recordings have to be here by then.
  await step('as far as one gets, and the next piece', await place(1), other, 8, false, 60000);
  await step('short pieces in a row', play({ type: 'playlist', playlist: { id: 'p', name: 'p', items: [saved('1', 'bossa-cafe', 3), saved('2', 'gulf-evening_qanun_in-rast', 4), saved('3', 'wedding-joy_two-step', 5)] } }), other, 4);
  await moved('another place in a short piece', await place(.2), { seconds: 3 });
  await step('and as far as one gets in it', await place(1), other, 5, false, 60000);

  // In a day the clock goes on: whatever place somebody chooses, the next block begins on time, or up to 20 seconds early where the old one has nothing longer left to play.
  const change = Date.now() + 80000; await step('a day, joined in the middle', play(day()), other, 4);
  await moved('another place in the day', await place(.3));
  await step('the next block', { type: 'volume', volume: 1 }, () => told.state.state.now?.request.styleId === 'string-quartet_clarinet_staccato' && !!(window.turned ??= Date.now()), 3, false, 100000);
  const off = await p.evaluate(() => turned) - change; check(off > -21000 && off < 8000, `it begins ${off} ms off the clock`);

  // Recordings that cannot be had: the music goes on where it is, and the page says where that is.
  await step('music that was not here before', play(style('wedding-joy_two-step', 77)), other, 2);
  const was = await p.evaluate(() => told.state.state.now.positionMs); await packs(false); await p.evaluate(() => { late.length = states.length = log.length = 0; delete told.reach; hush(); }); await p.evaluate(x => ask(x), await place(.9));
  const back = await until(() => { const s = states.at(-1); return !!s && s[5] === wish && Math.abs(s[3] - goal) > 60000; }, 30000), then = await p.evaluate(async () => ({ silence: await hush(), late: late.length, at: told.state.state.now?.positionMs, status: told.state.state.status, reach: told.reach?.ok, loading: told.loading?.part ?? null }));
  check(back && then.silence < 60 && !then.late && then.status === 'PLAYING' && then.reach === false && then.loading === null && then.at > was && then.at < was + 40000, `a place whose recordings cannot be reached: ${JSON.stringify(then)}, before ${was}`);
  // Out of a pause as well: better the old place than silence.
  await p.evaluate(() => ask({ type: 'pause' })); await until(() => told.state.state.status === 'PAUSED'); await wait(700); const rested = await p.evaluate(() => told.state.state.now.positionMs), t = Date.now();
  await p.evaluate(x => { ask(x); ask({ type: 'resume' }); }, await place(.9)); const heard = await until(sounds, 30000), ms = Date.now() - t; await wait(2000); const now = await p.evaluate(() => told.state.state.now.positionMs);
  check(heard && now > rested && now < rested + 10000, `and out of a pause: sound after ${ms} ms, at ${now}, before ${rested}`);
  await packs(true); await until(() => told.reach?.ok === true, 20000); await moved('and once they can be reached', await place(.9), { within: 25000 });
  await open(session); await p.evaluate(at => { window.goal = at; }, chosenAt);
  await step('the place that was chosen in a pause, after opening the page again', { type: 'resume' }, () => { const s = states.at(-1); return s?.[1] === 'PLAYING' && s[3] > goal + 1000 && s[3] < goal + 15000; }, 5, true);

  // Music that cannot be made. Only where the program can catch what JavaScript throws may the test break something. Chromium can, and this must not be left out in silence everywhere.
  if (!await p.evaluate(() => typeof WebAssembly.JSTag === 'object')) return check(BROWSER !== 'chromium', 'left out: music that gets stuck. In this browser nothing can be broken from outside.');
  const broken = on => p.evaluate(on => { w.postMessage({ broken: on }); log.length = 0; }, on), state = () => p.evaluate(() => told.state.state);
  const stick = async source => { await broken(true); await p.evaluate(x => ask(x), play(source)); const r = await until(() => told.state.state.status === 'ERROR', 90000); const s = await state(); check(r && !s.now && s.source && !s.offerContinue, `music that cannot be made: ${s.status}, ${await p.evaluate(() => log.length)} problems`); };
  await stick(style('gulf-evening_qanun_in-rast', 21)); await broken(false); await step('it comes back by itself', { type: 'volume', volume: 1 }, sounds, 5, true, 30000);

  await stick(style('bossa-cafe', 22)); await broken(false); const chosen = 'string-quartet_clarinet_staccato';
  await step('other music in its place', play(style(chosen, 23)), sounds, 5, true, 30000); const strange = await p.evaluate(id => states.filter(s => s[1] === 'PLAYING' && s[6] !== id).slice(0, 3), chosen); check(!strange.length, `and nothing else was heard before it ${JSON.stringify(strange)}`);

  await stick(style('wedding-joy_two-step', 24)); await broken(false); await p.evaluate(() => { ask({ type: 'stop' }); states.length = 0; }); await wait(1000); let loudest = 0; for (let i = 0; i < 90; i++) { loudest = Math.max(loudest, await p.evaluate(() => peak())); await wait(100); }
  const s = await state(); check(s.status === 'IDLE' && s.offerContinue && loudest < .002, `whoever stops the tries has silence: ${s.status}, ${loudest}`); await step('and can go on later', { type: 'resume' }, sounds, 5, true);

  // A sample is not cut off by a try. Afterwards the music is tried at once.
  await stick(style('bossa-cafe', 25)); await broken(false); const sample = await p.evaluate(() => new Promise(ok => { let far = 0; const t = performance.now(), f = e => { const d = JSON.parse(e.data); if (d.type !== 'sample') return; if (d.styleId) far = Math.max(far, d.progress); else if (far) { w.removeEventListener('message', f); ok({ far, ms: Math.round(performance.now() - t), status: told.state.state.status }); } }; w.addEventListener('message', f); ask({ type: 'style', id: 'gulf-evening_qanun_in-rast' }); }));
  check(sample.far > .97, `a sample meanwhile is heard to its end: ${JSON.stringify(sample)}`); await step('and then the music', { type: 'volume', volume: 1 }, sounds, 5, true, 20000);
});
