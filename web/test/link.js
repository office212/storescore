// Links that carry music: what engine/share/Link.kt reads out of an address, on the page. Usage: link.js <site folder> <picture folder>
const visit = require('./visit.js'), fs = require('fs');
const [, , folder, out] = process.argv, PIECE = 'style=cairo-cafe&with=oud,ney&seed=7&track=2&minutes=3', NAME = 'An Hour in the Courtyard';
(async () => {
  let bad = 0; const ok = (what, yes) => { console.log(yes ? 'ok  ' : 'BAD ', what); if (!yes) bad++; };
  const search = p => p.evaluate(() => location.search);
  let v = await visit({ folder, out }), p;
  try {
    p = await v.page(); await v.open(p, `${v.url}?lang=en&${PIECE}`); await v.wait(1500);
    // Links live long: this one has to mean the same piece in every version.
    ok('the piece itself is on the page: ' + NAME, await v.saysSoon(p, NAME)); ok('nobody is asked about a business', !await v.says(p, 'What kind of business?'));
    ok('nothing plays by itself', await p.evaluate(() => loud()) < .0005); ok('the address keeps the piece, without the language', await search(p) === '?' + PIECE); await v.shot(p, 'link-1');
    await v.press(p, 'Play ' + NAME); ok('one click plays it', await v.sound(p) != null); ok('and it is the one that plays: ' + await p.title(), await p.waitForFunction(n => document.title.startsWith(n), NAME, { timeout: 5000 }).then(() => true, () => false));
    await p.reload(); ok('loaded again, it is still there', await v.saysSoon(p, NAME, 20000));
    await v.press(p, 'More like this'); await v.wait(800); ok('other music, and the address says nothing any more', await search(p) === '');
    await v.open(p, `${v.url}?day=08:00-bossa-cafe,12:00-oud+cafe,20:00&sat=closed&fri=08:00-bossa-cafe,qqq,14:00`);
    ok('a day program is shown', await v.saysSoon(p, 'Use this program', 20000)); await v.wait(800); await v.shot(p, 'link-2'); ok('the address is plain', await search(p) === '');
    ok('what means nothing is said', await v.saysSoon(p, 'qqq')); await v.press(p, 'Use this program'); await v.wait(800);
    await v.wait(1500); const kept = await p.evaluate(() => { dispatchEvent(new Event('pagehide')); return localStorage.getItem('storescore.library') ?? ''; });
    ok('and used after a yes', /"FRIDAY"/.test(kept) && !/"SATURDAY"/.test(kept)); await v.shot(p, 'link-3');
  } catch (e) { bad++; console.log(e.message.slice(0, 600)); if (p) await v.shot(p, 'link-stuck').catch(() => { }); } finally { await v.close(); }
  if (v.errors.length) bad++;
  // A phone with Android, where the app can take over.
  v = await visit({ folder, out, phone: true, lang: 'he' });
  try {
    p = await v.page(); await v.open(p, `${v.url}?${PIECE}`); ok('on a phone the app is offered', await v.saysSoon(p, 'לפתוח באפליקציה')); await v.shot(p, 'link-4');
    const to = p.waitForRequest(/^intent:/, { timeout: 4000 }).then(r => r.url(), () => null); await v.press(p, 'לפתוח באפליקציה'); console.log('to', await to);
  } catch (e) { bad++; console.log(e.message.slice(0, 600)); } finally { await v.close(); }
  process.exit(bad ? 1 : 0);
})();
