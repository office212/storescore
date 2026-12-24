// A line that is hardly faster than the music, and one that swallows everything without a word, on a device that has no recordings yet. Does the speaker fall
// silent after a change, is it always the newest wish that comes, and is there music at all when nothing arrives any more?
// Usage: line.js <site folder> [delay of the server in ms]
require('./steps.js')(async ({ p, open, step, check, wait, serve, style, sounds }) => {
  const play = source => ({ type: 'play', source, title: null }), place = share => p.evaluate(share => window.place(share), share), until = (what, ms) => p.waitForFunction(what, null, { timeout: ms, polling: 20 }).then(() => true, () => false);
  const heard = id => `told.state.state.status === 'PLAYING' && told.state.state.now?.request.styleId === '${id}'`, now = () => p.evaluate(() => ({ status: told.state.state.status, name: told.state.state.now?.title.en, next: told.state.state.next?.title.en, style: told.state.state.now?.request.styleId, loading: told.loading?.part ?? null }));
  const quiet = async seconds => { let most = 0; for (const t = Date.now(); Date.now() - t < seconds * 1000; await wait(50)) most = Math.max(most, await p.evaluate(() => peak())); return most < .002; };

  // Three megabits in a second, and a list in which every piece has instruments of its own. Once there is plenty of music in stock, all of the next piece is sent
  // for, which takes this line twenty seconds. What is chosen then must not stand behind it, and the stock is gone. The first seconds of all may stumble here,
  // because everything is needed at once: docs/WEB.md says so.
  await serve('line?375'); const list = { type: 'playlist', playlist: { id: 'l', name: 'l', items: ['bossa-cafe', 'hasidic-pop', 'cairo-cafe'].map((styleId, n) => ({ type: 'style', id: styleId, styleId, seed: 11 + n, limit: { type: 'tracks', count: 1 } })) } };
  for (const [name, change, done] of [['another place', () => place(.75), () => there()], ['other music', () => play(style('wedding-joy_two-step', 3)), heard('wedding-joy_two-step')]]) {
    await open(null, true); await p.evaluate(x => ask(x), play(list)); check(await until(sounds, 60000) && await until(() => { const n = told.state.state.now; return n.composed * n.durationMs - n.positionMs > 80000; }, 120000), 'plenty of music on a thin line'); await wait(3000); await step(`${name} on a thin line`, await change(), done, 25, false, 60000);
  }
  if (process.env.THIN) return;

  // "Next" while the chosen music is still on its way does not throw it away, whether something plays meanwhile or not. For this the line is fast enough for any music.
  await serve('line?2000');
  await step('next, while other music is on its way', [play(style('wedding-joy_two-step', 4)), 300, { type: 'next' }], heard('wedding-joy_two-step'), 4, false, 60000);
  await p.evaluate(() => ask({ type: 'stop' })); await wait(1500); await step('and out of silence', [play(style('gulf-evening_qanun_in-rast', 5)), 300, { type: 'next' }], heard('gulf-evening_qanun_in-rast'), 4, true, 60000);
  // Whoever goes back into the piece that is still heard and then wants the next one means the one that is announced.
  const was = await now(); await step('next, a place in the old piece, next', [{ type: 'next' }, 250, await place(.7), 250, { type: 'next' }], () => told.state.state.now && told.state.state.now.title.en === before.next?.title.en, 8, false, 60000);
  const is = await now(); check(is.name === was.next, `the piece that was announced: ${was.next}, and not the one after it: ${is.name}`);

  // Play and at once pause again: a start that is called off does not go ahead.
  for (const ms of [5, 30, 60, 100, 200]) {
    await p.evaluate(() => ask({ type: 'pause' })); await until(() => told.state.state.status === 'PAUSED', 5000); await wait(500); const x = await place(ms % 40 ? .3 : .6);
    await p.evaluate(async ([x, ms]) => { ask(x); ask({ type: 'resume' }); await new Promise(f => setTimeout(f, ms)); ask({ type: 'pause' }); }, [x, ms]); await wait(400);
    const silent = await quiet(5), s = await now(); check(silent && s.status === 'PAUSED' && s.loading == null, `play and pause ${ms} ms later: ${JSON.stringify(s)}, silent ${silent}`);
  }

  // Nothing arrives any more, and nothing fails either. The chosen place is given up, and the music goes on where it was.
  await serve('line?0'); await open(null, true); await step('start', play(style('cairo-cafe', 6)), sounds, 25, true, 60000);
  await p.evaluate(() => ask({ type: 'pause' })); await until(() => told.state.state.status === 'PAUSED', 5000); await wait(700); const rested = await p.evaluate(() => told.state.state.now.positionMs), x = await place(.95), t = Date.now();
  await serve('hold?ssp'); await p.evaluate(x => { ask(x); ask({ type: 'resume' }); }, x); const back = await until(sounds, 40000), ms = Date.now() - t; await wait(1500); const at = await p.evaluate(() => told.state.state.now.positionMs), reach = await p.evaluate(() => told.reach?.ok);
  check(back && ms < 20000 && at > rested && at < rested + 10000 && reach === false, `a line that swallows everything: sound after ${ms} ms, at ${at}, before ${rested}, reach ${reach}`);
  await serve('go'); check(await until(() => told.reach?.ok === true, 30000), 'and it is noticed when something arrives again');
  await step('and the place can be had', await place(.95), () => there(), 5, false, 30000);
});
