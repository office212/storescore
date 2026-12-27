// A hand on the melody: with the mouse or a finger, with the keys, through a screen reader and from the lock screen, and what the page does when music cannot be
// made. With a picture of the dot while it is held. Usage: hand.js <site folder> <picture folder> [he|en] [phone]
const visit = require('./visit.js'), { name: BROWSER } = require('./browser.js');
const [, , folder, out, lang = 'en', phone] = process.argv;
const W = lang === 'he' ? { cafe: 'בית קפה', line: 'מיקום בקטע', stuck: 'המוזיקה נתקעה', stop: 'להפסיק לנסות' } : { cafe: 'Cafe', line: 'Position in track', stuck: 'The music got stuck', stop: 'Stop trying' };
(async () => {
  const v = await visit({ folder, out, lang, phone, watch: false }), t0 = Date.now(); let bad = 0;
  const check = (what, ok, more = '') => { if (!ok) bad++; console.log(`${ok ? 'ok  ' : 'BAD '} ${Math.round((Date.now() - t0) / 1000)} s: ${what} ${typeof more === 'string' ? more : JSON.stringify(more)}`); return ok; };
  // What the system is told of the music, and the keys that it gets for it. The worker can be broken from here, and the screens can be stopped as on a page that nobody sees.
  await v.c.addInitScript(() => {
    const m = navigator.mediaSession, on = m?.setActionHandler.bind(m), say = m?.setPositionState?.bind(m); window.keys = {}; window.bars = [];
    if (m) { m.setActionHandler = (k, f) => { on(k, f); keys[k] = f; }; m.setPositionState = s => { window.bar = s && { ...s, on: m.playbackState === 'playing', since: performance.now() }; if (s) bars.push(Math.round(s.position * 10) / 10); say?.(s); }; }
    // Where the system believes the music is. A browser that tells the system nothing is asked for the player's own word.
    window.place = () => { const b = m ? { ...bar, on: m.playbackState === 'playing' } : window.heard; return b.position + (b.on ? (performance.now() - b.since) / 1000 : 0); };
    const Real = Worker; window.Worker = class extends Real { constructor(url, how) {
      super(URL.createObjectURL(new Blob([`import '${location.origin}/test/said.js'; import '${url}';`], { type: 'text/javascript' })), how); if (window.music) return; window.music = this; // The first one plays. The second makes files and melodies.
      this.addEventListener('message', e => { if (e.data?.late) return e.stopImmediatePropagation(); // Meant for a test, and not a word that the page knows.
        const d = typeof e.data === 'string' && JSON.parse(e.data), now = d.type === 'state' && d.state.now; if (now) window.heard = { position: now.positionMs / 1000, duration: now.durationMs / 1000, on: d.state.status === 'PLAYING', since: performance.now(), piece: now.request.seed, names: Object.values(now.title) }; });
    } postMessage(m, ...r) { if (typeof m === 'string' && JSON.parse(m).type === 'pause') window.calledOff = true; super.postMessage(m, ...r); } };
    const draw = requestAnimationFrame.bind(window); let kept = null; window.requestAnimationFrame = f => kept ? kept.push(f) : draw(f); window.unseen = yes => { if (yes) kept ??= []; else { const all = kept; kept = null; all?.forEach(f => draw(f)); } };
  });
  let p;
  try {
    // Whoever presses before the player is here gets music as well, and the page itself does not call it off again.
    p = await v.page(); await v.hold('heads.bin'); await v.open(p, `${v.url}?lang=${lang}`); await v.press(p, W.cafe); await v.wait(800); await v.go();
    check('music, though the player was not here yet', await v.sound(p) != null && !await p.evaluate(() => window.calledOff)); await p.waitForFunction(() => (navigator.mediaSession ? window.bar : window.heard) && window.place() > 3, null, { timeout: 15000, polling: 100 }).catch(() => { });
    const line = await v.where(p, W.line), of = await p.evaluate(() => (window.bar ?? heard).duration), x = share => line.x + line.width * share, y = line.y + 26, place = () => p.evaluate(() => window.place());
    /** Whether the music has gone on from [was], as told by [since], and nothing else has happened. Drawing takes long without a graphics chip, so the clock is asked how far it should be. */
    const since = async () => [await place(), Date.now()], goesOn = async ([was, t]) => { const at = await place(), off = at - was - (Date.now() - t) / 1000; return [Math.abs(off) < 3.5, `${at.toFixed(1)} s, ${off.toFixed(1)} s off`]; };
    /** The music is at [to], a share of the piece, a moment after [from]. */
    const near = async (what, to, from = Date.now()) => { let at; for (; Date.now() - from < 4000;) { at = await place(); if (Math.abs(at - to * of) < 6) break; await v.wait(50); } return check(what, Math.abs(at - to * of) < 6, `${at.toFixed(1)} s of ${of.toFixed(1)}, asked for ${(to * of).toFixed(1)}`); };
    /**
     * Once the new place, a share [to] of the piece, was told, the old one is never told again. The player in its worker goes on naming that until it has heard
     * of the wish, and the dot would jump back and forth. A browser that tells the system nothing has no such list.
     */
    const straight = async (what, to) => { const told = await p.evaluate(() => navigator.mediaSession ? bars : null); if (!told) return; const at = to * of, first = told.findIndex(b => Math.abs(b - at) < 2), after = told.slice(first); check(what, first >= 0 && after.every(b => b > at - 2 && b < at + 15), told.slice(-12)); };
    const forget = () => p.evaluate(() => { bars.length = 0; });
    const finger = phone && BROWSER === 'chromium' && await v.c.newCDPSession(p), touch = (type, x, y) => finger.send('Input.dispatchTouchEvent', { type, touchPoints: x == null ? [] : [{ x, y }] });
    const hold = async (from, to) => { for (let i = 0; i <= 12; i++) { const at = x(from + (to - from) * i / 12); if (finger) await touch(i ? 'touchMove' : 'touchStart', at, y); else { await p.mouse.move(at, y); if (!i) await p.mouse.down(); } await v.wait(25); } };
    const leave = () => finger ? touch('touchEnd') : p.mouse.up();

    await p.evaluate(() => hush()); let was = await since(); await hold(.05, .6); await v.wait(600); check('the music goes on while the dot is held', ...await goesOn(was)); await v.shot(p, 'hand-holds');
    await forget(); await leave(); await near('it follows when the dot is let go', .6);
    await v.wait(6000); const there = await place(), gap = await p.evaluate(() => hush()); check('it goes on from there, without a gap', there > .6 * of + 1.5 && there < .6 * of + 12 && gap < 60 && !v.late, `${(there - .6 * of).toFixed(1)} s later, ${gap} ms silent, ${v.late} late`); await straight('and the old place was never told again', .6);
    await v.touch(p, x(.2), y); await near('a tap is enough', .2);
    if (finger) {
      was = await since(); await hold(.2, .8); await touch('touchCancel'); await v.wait(1200); check('a finger that the system takes away has chosen nothing', ...await goesOn(was));
      was = await since(); await touch('touchStart', x(.7), y); for (let i = 1; i < 9; i++) await touch('touchMove', x(.7) + i * 2, y - i * 14); await touch('touchEnd'); await v.wait(1200); check('nor has one that moves upwards', ...await goesOn(was));
    }
    if (!phone) {
      // The drawing hears nothing of a mouse that is let go outside. Without help it would go on dragging.
      await hold(.2, .5); await p.evaluate(at => document.body.dispatchEvent(new MouseEvent('mouseup', { clientX: at, clientY: -30, bubbles: true, composed: true })), x(.5)); await near('the mouse may be let go outside the window', .5); await p.mouse.up();
      was = await since(); await p.mouse.move(x(.9), y); await v.wait(1200); check('and afterwards the dot does not hang on to it', ...await goesOn(was));
      for (let i = 0; i < 4; i++) await p.keyboard.press('ArrowRight', { delay: 30 }); const step = Math.max(5 / of, .01) * of; let at; for (const t = Date.now(); Date.now() - t < 5000; await v.wait(100)) { at = await place() - .5 * of; if (at > 4 * step) break; } check('the arrow keys go on from there', at > 4 * step && at < 4 * step + 12, `${at.toFixed(1)} s`);
      await p.keyboard.press('Home', { delay: 30 }); await near('and the key for the beginning', 0); await p.keyboard.press('Space', { delay: 30 }); check('the space bar still pauses', await v.sound(p, false, 4000) != null);
      await p.keyboard.press('End', { delay: 30 }); await near('half a minute before the end is as far as it goes, in a pause too', 1 - 30 / of); check('silently', await p.evaluate(() => loud()) < .001); await p.keyboard.press('Home', { delay: 30 }); await near('back again', 0); await p.keyboard.press('Space', { delay: 30 }); check('and lets it go on', await v.sound(p, true, 6000) != null);
    }

    // As a screen reader finds it: a slider with a name, words for where it is, and steps. The browser itself moves it.
    const slider = () => p.evaluate(name => { const e = [...document.querySelectorAll('#reader input')].find(e => e.getAttribute('aria-label') === name); return e && { way: getComputedStyle(e).direction, min: +e.min, max: +e.max, step: +e.step, text: e.getAttribute('aria-valuetext')?.replace(/[‎‏]/g, '') }; }, W.line);
    // It is told a moment after the picture has changed. What moves it from here starts out from what it was told.
    let s; for (const t = Date.now(); Date.now() - t < 6000; await v.wait(100)) { s = await slider(); const [, m, sec] = /^(\d+):(\d\d)/.exec(s?.text) ?? []; if (Math.abs(m * 60 + +sec - await place()) < 11) break; }
    check('a screen reader finds a slider', s && s.way === 'ltr' && s.min === 0 && Math.abs(s.max - of) < 1.1 && Math.abs(s.step - s.max / 20) < .01 && /^\d+:\d\d \D+ \d+:\d\d$/.test(s.text), s);
    const from = await place(); await p.evaluate(name => { const e = [...document.querySelectorAll('#reader input')].find(e => e.getAttribute('aria-label') === name); e.focus(); e.stepUp(3); e.dispatchEvent(new Event('input', { bubbles: true })); e.dispatchEvent(new Event('change', { bubbles: true })); }, W.line);
    // Without a graphics chip the page may be busy with a picture for more than a second first.
    let moved, on; for (const t = Date.now(); on = (Date.now() - t) / 1000, on < 6; await v.wait(100)) { moved = await place() - from; if (on > 1.2 && Math.abs(moved - 3 * s.step - on) < 4) break; }
    check('and three steps of it move the music by as much', Math.abs(moved - 3 * s.step - on) < 4, `${moved.toFixed(1)} s after ${on.toFixed(1)}, a step is ${s.step.toFixed(1)}`);

    // The lock screen of a page that nobody sees. There the screens stand still.
    if (await p.evaluate(() => !!navigator.mediaSession)) {
      const media = () => p.evaluate(() => ({ state: navigator.mediaSession.playbackState, name: navigator.mediaSession.metadata?.title, text: navigator.mediaSession.metadata?.artist, tab: document.title })), key = (k, more) => p.evaluate(([k, more]) => keys[k]({ action: k, ...more }), [k, more]);
      check('the system gets the keys it needs, and none that would take the place of the next piece', await p.evaluate(() => ['play', 'pause', 'nexttrack', 'seekto'].every(k => keys[k]) && !['seekbackward', 'seekforward', 'previoustrack'].some(k => keys[k])));
      await p.evaluate(() => unseen(true)); await forget(); await key('seekto', { seekTime: of * .4 }); await near('the bar on the lock screen moves the music', .4); await v.wait(1500); await straight('and does not jump back', .4); was = await since(); await key('seekto', { seekTime: of * .8, fastSeek: true }); await v.wait(800); check('but not while a finger is still on it', ...await goesOn(was));
      await key('pause'); check('pause on the lock screen', await v.sound(p, false, 4000) != null && (await media()).state === 'paused', await media()); await key('seekto', { seekTime: of * .3 }); await near('its bar in a pause', .3);
      await key('play'); check('and play after it', await v.sound(p, true, 6000) != null && (await media()).state === 'playing', await media()); await near('from the chosen place', .3);
      const old = await p.evaluate(() => heard.piece); await key('nexttrack'); check('the next piece has its name there and on the tab', await p.waitForFunction(old => { const name = navigator.mediaSession.metadata?.title; return heard.piece !== old && heard.names.includes(name) && document.title.startsWith(name); }, old, { timeout: 15000, polling: 100 }).then(() => true, () => false), await media());
      await p.evaluate(() => unseen(false)); await v.wait(800);

      // Music that cannot be made, on a page that nobody sees. Only where the program can catch what JavaScript throws may the test break something.
      if (await p.evaluate(() => typeof WebAssembly.JSTag === 'object')) {
        const broken = on => p.evaluate(on => music.postMessage({ broken: on }), on);
        // Other music, whose recordings are not here yet.
        const stick = async styleId => { await broken(true); await p.evaluate(styleId => music.postMessage(JSON.stringify({ type: 'play', source: { type: 'endless', item: { type: 'style', id: 'x', styleId, seed: 21 } }, title: { en: 'Test', he: 'בדיקה' } })), styleId); return p.waitForFunction(t => document.title.startsWith(t), W.stuck, { timeout: 60000, polling: 100 }).then(() => true, () => false); };
        const errors = v.errors.length; await p.evaluate(() => unseen(true)); const told = await stick('gulf-evening_qanun_in-rast'), m = await media();
        check('a page in the background says that the music got stuck, and counts as a player', told && m.state === 'playing' && m.text && m.text !== 'StoreScore', m); await p.evaluate(() => unseen(false)); await v.wait(800); await v.shot(p, 'hand-stuck'); check('the screen says it too', await v.says(p, W.stuck) && !!await v.look(p, W.stop));
        await broken(false); check('it comes back by itself', await v.sound(p, true, 30000) != null); await v.wait(1500); check('and the tab has the name of the piece', !(await media()).tab.startsWith(W.stuck), await media());
        check('stuck again', await stick('wedding-joy_two-step')); await key('pause'); await broken(false); await v.wait(9000); check('pause on the lock screen ends the tries', await p.evaluate(() => loud()) < .001 && (await media()).state !== 'playing', await media());
        await key('play'); check('and play makes music again', await v.sound(p, true, 15000) != null); await v.shot(p, 'hand-after'); v.errors.splice(errors, v.errors.length, ...v.errors.slice(errors).filter(e => !e.includes('broken by the test')));
      } else check('left out: music that gets stuck. In this browser nothing can be broken from outside.', BROWSER !== 'chromium');
    } else console.log('left out: the lock screen. This browser tells the system nothing of its music.');
  } catch (e) { bad++; console.log(e.stack.slice(0, 900)); if (p) await v.shot(p, 'hand-lost').catch(() => { }); } finally { await v.close(); }
  console.log('errors on the page:', v.errors.length ? v.errors.map(e => e.slice(0, 400)) : 'none'); process.exit(bad || v.errors.length ? 1 : 0);
})();
