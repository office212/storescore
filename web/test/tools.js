// A browser with an AI assistant (WebMCP): what the page offers it, and whether it does it. The browser's part is played here, in both forms of the draft.
// Usage: tools.js <site folder> <picture folder>
const visit = require('./visit.js');
const [, , folder, out] = process.argv;
const browser = form => {
  const tools = globalThis.offered = {};
  const has = { registerTool: async t => { const n = t.naturalLanguageProperties ?? t; if (!n.description || n.inputSchema?.type !== 'object') throw new Error('no such tool'); tools[t.name] = { run: t.execute, reads: n.annotations.readOnlyHint ?? n.annotations.effectHint === 'none' }; } };
  if (form === 'new') Object.defineProperty(window, 'toolManager', { value: has }); else Object.defineProperty(document, 'modelContext', { value: has });
};
(async () => {
  let bad = 0; const ok = (what, yes, more = '') => { console.log(yes ? 'ok  ' : 'BAD ', what, more); if (!yes) bad++; };
  for (const form of ['before', 'new']) {
    const v = await visit({ folder, out }); let p;
    const call = async (name, args = {}) => { const r = await p.evaluate(([n, a]) => offered[n].run(a), [name, args]); if (r.error) console.log('    ', name, r.error); return r; };
    try {
      p = await v.page(); await p.addInitScript(browser, form); await v.open(p, `${v.url}?lang=en&style=bossa-cafe`); await v.wait(1500);
      ok(`${form}: ten tools`, await p.evaluate(() => Object.keys(offered).length) === 10);
      ok('it finds music by Hebrew words', (await call('find_music', { words: 'עוד רגוע' })).styles.length > 3);
      const made = await call('make_link', { style: 'cairo-cafe', instruments: ['oud', 'ney'], track: 2 }); ok('it makes a link', /style=cairo-cafe/.test(made.link), made.link);
      if (form === 'new') continue;
      const s = await call('play_music', { link: made.link }); ok('it plays it', s.now?.link === made.link && s.status === 'playing', `${s.status}: ${s.now?.title} ${s.note ?? ''}`); await v.wait(500); await v.shot(p, 'tools-1');
      await p.mouse.click(700, 5); ok('and it is heard', await v.sound(p) != null);
      ok('it pauses it', (await call('control_playback', { action: 'pause', volume_percent: 50 })).status === 'paused');
      ok('it keeps it', (await call('save_music', { link: made.link, title: 'Courtyard' })).title === 'Courtyard'); ok('and finds it again', (await call('list_saved_music')).pieces[0]?.title === 'Courtyard');
      const file = p.waitForEvent('download', { timeout: 60000 }).then(d => d.suggestedFilename(), e => e.message); const f = await call('save_file', { style: 'corner-piano', minutes: 1 }); ok('it makes a file', f.finished === true && /\.mp3$/.test(await file), await file);
      const d = await call('propose_day_program', { day: '08:00-bossa-cafe,12:00-oud cafe,20:00', sat: 'closed' }); ok('it shows a program', d.shown && await v.saysSoon(p, 'Use this program', 20000)); await v.wait(600); await v.shot(p, 'tools-2');
      ok('which nobody has taken over yet', (await call('get_state')).has_day_program === false);
      ok('nonsense is refused in words', /style/.test((await call('play_music', { style: 'qqqq' })).error ?? ''));
    } catch (e) { bad++; console.log('BAD ', e.message.slice(0, 600)); if (p) await v.shot(p, 'tools-stuck').catch(() => { }); } finally { await v.close(); }
    if (v.errors.length) bad++;
  }
  process.exit(bad ? 1 : 0);
})();
