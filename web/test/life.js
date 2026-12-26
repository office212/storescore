// What can happen to a page that is open: keys, a second tab, the internet going away and coming back, opening it again without the internet, a new
// version. Usage: life.js <site folder> <picture folder>
const visit = require('./visit.js'), { name } = require('./browser.js'), fs = require('fs'), path = require('path');
const [, , folder, out] = process.argv, OFF = 'The recorded instruments cannot be reached', NEW = 'There is a new version of StoreScore';
(async () => {
  // A copy, because this test publishes a new version of it.
  const mine = path.join(out, 'site-of-life'); fs.rmSync(mine, { recursive: true, force: true }); fs.cpSync(folder, mine, { recursive: true });
  const v = await visit({ folder: mine, out, watch: false }); let bad = 0;
  const check = (what, ok, more = '') => { if (!ok) bad++; console.log(`${ok ? 'ok  ' : 'BAD '} ${what} ${more}`); };
  try {
    // A slow line: the screens are here, the player is not.
    await v.hold('/player.wasm$'); const slow = await v.b.newContext({ locale: 'en-US' }), s = await slow.newPage(); await v.open(s); await v.press(s, 'Cafe');
    check('a button answers before the player is here', await v.saysSoon(s, 'Preparing music')); await v.shot(s, 'life-before-the-player'); await v.go(); await slow.close();

    const p = await v.page(); await v.open(p); await v.press(p, 'Cafe'); const first = await v.sound(p); check('music after a click', first != null, `${first} ms`);
    const media = () => p.evaluate(() => ({ state: navigator.mediaSession.playbackState, title: navigator.mediaSession.metadata?.title }));
    await v.wait(1500); let m = await media(); check('the system knows what plays', m.state === 'playing' && !!m.title, m.title);
    check('the tab shows it', (await p.title()).startsWith(m.title));
    await p.keyboard.press('Space'); check('the space bar pauses', await v.sound(p, false, 4000) != null); await v.wait(500); m = await media(); check('the system knows that too', m.state === 'paused');
    await p.keyboard.press('Space'); check('and lets it go on', await v.sound(p, true, 4000) != null);

    // Every screen that opens keeps the page from everything else for a moment. The speaker must not notice.
    await p.evaluate(() => hush()); await v.press(p, 'Close the player'); for (const name of ['Styles', 'Create', 'Day', 'Mine', 'Home']) { await v.press(p, name); await v.wait(1200); }
    await p.evaluate(() => { const t = performance.now(); while (performance.now() - t < 1000); }); await v.wait(500); const silent = await p.evaluate(() => hush()); check('no gap while screens open, nor in a page that is busy for a second', silent < 60, `${silent} ms`); check('every recording was here before it was played', v.late === 0, v.late);

    const field = () => p.evaluate(() => { let e = document.activeElement; while (e?.shadowRoot?.activeElement) e = e.shadowRoot.activeElement; return e?.value; });
    // Without a graphics chip a dialog can take long to open, and what is typed before that belongs to the page: a space would pause the music.
    await v.press(p, 'Settings'); await v.wait(900); await v.press(p, 'Name of the business'); for (let i = 0; i < 40 && !await v.look(p, 'Save'); i++) await v.wait(200); await v.wait(500);
    await v.press(p, 'Name'); for (let i = 0; i < 40 && await field() === undefined; i++) await v.wait(200); await v.wait(300);
    // Playwright cannot press keys in a Firefox that are not on an American keyboard.
    const word = name === 'firefox' ? 'Danas cafe' : 'Dana’s café דנה'; await p.keyboard.type(word + ' 24', { delay: 40 }); for (let i = 0; i < 3; i++) { await v.wait(250); await p.keyboard.press('Backspace', { delay: 40 }); } await v.wait(300);
    let text = await field(); for (let i = 0; i < 20 && text !== word; i++) { await v.wait(200); text = await field(); } check('takes what is typed, spaces too', text === word, JSON.stringify(text)); check('while the music plays on', await v.sound(p, true, 1000) != null);
    await p.keyboard.press('Escape', { delay: 40 }); await v.wait(700); check('Escape closes the dialog', await field() === undefined); await v.shot(p, 'life-after-escape');
    check('and a screen reader finds the page again', await v.where(p, 'Name of the business') != null && !await v.look(p, 'Save'));
    const onOff = () => p.evaluate(() => [...document.querySelectorAll('#reader [role=switch]')].find(e => e.textContent.startsWith('Open by itself')).ariaChecked);
    const was = await onOff(); await p.evaluate(() => [...document.querySelectorAll('#reader [role=switch]')].find(e => e.textContent.startsWith('Open by itself')).click()); await v.wait(800); check('and can press a switch and hear that it moved', was === 'false' && await onOff() === 'true', `${was} ${await onOff()}`);

    // A phone takes the graphics memory away from a page in the background, and gives it back. Some browsers show the last picture meanwhile, so afterwards
    // there has to be a new one.
    const chip = await p.evaluateHandle(() => { const g = document.getElementById('app').shadowRoot.querySelector('canvas').getContext('webgl2'); return { g, x: g.getExtension('WEBGL_lose_context') }; });
    const full = async () => { const s = await p.screenshot(); return s.length > 60000 ? s : null; }, lost = () => chip.evaluate(c => c.g.isContextLost()); const errors = v.errors.length;
    const before = await full(); await chip.evaluate(c => c.x.loseContext()); await v.wait(800); const taken = await lost(); await chip.evaluate(c => c.x.restoreContext()); await v.wait(1500);
    await v.press(p, 'Styles'); await v.wait(1500); const after = await full(); check('the picture comes back when it was taken away', before && taken && !await lost() && after && !after.equals(before), `${!!before} ${taken} ${!!after}`);
    check('and the music never noticed', await p.evaluate(() => loud()) > 0); await v.shot(p, 'life-picture-back');
    // And when it does not come back?
    await chip.evaluate(c => c.x.loseContext()); check('if it does not come back, the page says so', await p.waitForFunction(() => document.getElementById('say')?.textContent.startsWith('The graphics'), null, { timeout: 15000 }).then(() => true, () => false)); await v.shot(p, 'life-no-picture');
    await chip.evaluate(c => c.x.restoreContext()); await v.wait(1500); await v.press(p, 'Home'); await v.wait(1500); check('and when it comes back after all, everything is there again', !await p.$('#hello') && !!await full());
    // What was to be drawn when the memory went is drawn into nothing, and WebKit calls each stroke of it an error.
    v.errors.splice(errors, v.errors.length, ...v.errors.slice(errors).filter(e => !/^WebGL: INVALID_OPERATION/.test(e)));

    const w = await v.page(); await w.addInitScript(() => { const old = HTMLCanvasElement.prototype.getContext; HTMLCanvasElement.prototype.getContext = function (kind, ...r) { return /webgl/.test(kind) ? null : old.call(this, kind, ...r); }; });
    await w.goto(v.url); await w.waitForSelector('#act', { timeout: 20000 }).catch(() => { }); check('who cannot see the page is told why', (await w.textContent('#say').catch(() => '')).includes('WebGL')); await v.shot(w, 'life-no-webgl'); await w.close();

    const q = await v.page(); await q.goto(v.url); await q.waitForSelector('#act', { timeout: 20000 }).catch(() => { }); await v.shot(q, 'life-second-tab');
    check('a second tab asks', (await q.textContent('#say').catch(() => '')).includes('another tab')); check('and the first plays on', await p.evaluate(() => loud()) > 0);
    await q.click('#act'); await q.waitForFunction(() => !document.getElementById('hello'), null, { timeout: 30000 }); await v.wait(800);
    check('the first says that it handed over', (await p.textContent('#say').catch(() => '')).includes('another tab')); await v.shot(q, 'life-took-over');
    check('and the second can go on', await v.press(q, 'Play') && await v.sound(q) != null); await p.close();

    // The player is some way ahead by now, and lives on that.
    await v.wait(15000);
    await v.packs(false); await v.press(q, 'Next'); const seen = await v.where(q, OFF, 60000); check('without the internet it says so', !!seen); await v.shot(q, 'life-offline');
    check('the music plays on', await v.sound(q, true, 2000) != null);
    await v.packs(true); let gone = false; for (let i = 0; i < 150 && !gone; i++) { gone = !await v.look(q, OFF); await v.wait(200); } check('and forgets it when the internet is back', gone); check('still music', await v.sound(q, true, 3000) != null);

    await v.wait(10000); await q.waitForFunction(async () => !!await caches.match('./'), null, { timeout: 60000 });
    console.log('     on the disk:', await q.evaluate(async () => { try { const all = []; for await (const [n, h] of (await navigator.storage.getDirectory()).entries()) all.push(h.kind === 'file' ? `${n} ${(await h.getFile()).size}` : n + '/'); return all.join(', '); } catch (e) { return String(e); } })); v.serverAway(); await v.wait(300);
    const again = await v.open(q).catch(e => null); check('opens without any server', again != null, `${again} ms`); await v.shot(q, 'life-no-server');
    let offers = false, wrong = false; for (let i = 0; i < 25 && !offers; i++) { offers = await v.says(q, 'Press play to carry on.'); wrong ||= await v.says(q, 'Ready to play'); await v.wait(200); } check('offers to continue, and nothing else before', offers && !wrong); check('and plays what it has kept', await v.press(q, 'Play') && await v.sound(q) != null); await v.wait(5000); check('five seconds later as well', await v.sound(q, true, 1000) != null);
    await v.serverBack();

    // Somebody publishes, and three hours pass.
    const old = fs.readdirSync(mine).find(f => /^[0-9a-f]{12}$/.test(f)), next = 'abcdef012345'; await q.clock.install(); await v.open(q);
    fs.cpSync(path.join(mine, old), path.join(mine, next), { recursive: true }); for (const f of ['index.html', 'sw.js']) fs.writeFileSync(path.join(mine, f), fs.readFileSync(path.join(mine, f), 'utf8').replaceAll(old, next));
    await q.clock.fastForward('03:00:05'); await q.clock.resume(); check('a new version is offered', !!await v.where(q, NEW, 8000)); await v.shot(q, 'life-new-version');
    // On a slow line the script that keeps the page is there long before the page is.
    await v.hold(next + '.*(wasm|bin)$'); await v.press(q, 'Open it now'); await v.wait(3000); await v.go(); await q.waitForFunction(() => !document.getElementById('hello'), null, { timeout: 30000 }); check('and opens', (await q.content()).includes(next));
    let caches = []; for (let i = 0; i < 30 && !caches.includes(next); i++) { await v.wait(1000); caches = await q.evaluate(async () => (await window.caches.keys())); } check('and is kept on the device', caches.includes(next), caches.join(' '));
  } catch (e) { bad++; console.log(e.stack.slice(0, 900)); } finally { await v.close(); fs.rmSync(mine, { recursive: true, force: true }); }
  console.log('errors on the page:', v.errors.length ? v.errors.map(e => e.slice(0, 400)) : 'none'); process.exit(bad ? 1 : 0);
})();
