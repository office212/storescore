// A visit from the first click to a saved file, with a picture of every step. Usage: journey.js <site folder> <picture folder> [he|en] [phone]
const visit = require('./visit.js'), { name: BROWSER } = require('./browser.js'), path = require('path'), fs = require('fs');
const [, , folder, out, lang = 'en', phone] = process.argv;
const W = lang === 'he' ? { cafe: 'בית קפה', close: 'סגירת הנגן', tabs: ['סגנונות', 'יצירה', 'היום', 'שלי'], line: 'מיקום בקטע', save: 'שמירה כקובץ', make: 'שמירת הקובץ', give: 'שמירה במכשיר' }
  : { cafe: 'Cafe', close: 'Close the player', tabs: ['Styles', 'Create', 'Day', 'Mine'], line: 'Position in track', save: 'Save as a file', make: 'Save the file', give: 'Save to this device' };
(async () => {
  const v = await visit({ folder, out, lang, phone }); let bad = 0; const fail = async (what, p) => { bad++; console.log(what); console.log(await v.tree(p)); };
  // Each of these screens is rich in light and colour. The empty page is not, and a visit goes well on it all the same: Safari 27.2 once showed nothing else.
  const shot = async (p, name) => { const n = await v.shot(p, name); if (n < 200000) await fail(`NOTHING TO SEE in ${name}: ${n} bytes`, p); };
  let p;
  try {
    p = await v.page(); console.log('ready after', await v.open(p, `${v.url}?lang=${lang}`), 'ms'); await v.wait(1200); await shot(p, '1-first');
    if (await v.press(p, W.cafe)) { const ms = await v.sound(p); if (ms == null) await fail('NO SOUND', p); else console.log('first sound', ms, 'ms after the click'); } else await fail('no cafe', p);
    await shot(p, '2-playing'); await v.wait(6000); await shot(p, '3-playing-later'); console.log('title:', await p.title());
    // Another place, chosen on the melody. It runs from left to right in Hebrew too. The rest of this is in hand.js.
    const line = await v.where(p, W.line), clock = () => p.evaluate(name => ([...document.querySelectorAll('#reader input')].find(e => e.getAttribute('aria-label') === name)?.getAttribute('aria-valuetext')?.match(/\d+(:\d+)+/g) ?? []).map(t => t.split(':').reduce((a, b) => a * 60 + +b, 0)), W.line);
    if (!line) await fail('no melody to touch', p); else {
      await p.evaluate(() => hush()); await v.touch(p, line.x + line.width * .7, line.y + 26); await v.wait(2500); const [at, of] = await clock(); await v.wait(12000); const [later] = await clock(), gap = await p.evaluate(() => hush());
      if (Math.abs(at / of - .7) < .04 && later > at && later < at + 30 && gap < 60) console.log(`another place: ${at} of ${of} s, later ${later}, silent for ${gap} ms`); else await fail(`THE PLACE: ${at} of ${of} s, later ${later}, silent for ${gap} ms`, p); await shot(p, '3-another-place');
    }
    // Every screen that opens keeps the page from everything else for a moment. The speaker must not notice.
    await p.evaluate(() => hush()); await v.press(p, W.close); for (const tab of W.tabs) { await v.press(p, tab); await v.wait(1500); }
    const silent = await p.evaluate(() => hush()); if (silent < 60) console.log('no gap while screens open:', silent, 'ms'); else await fail(`SILENT for ${silent} ms while screens open`, p);
    await v.press(p, await p.evaluate(() => navigator.mediaSession.metadata.title)); await v.wait(1200);
    const got = []; p.on('download', d => { const f = path.join(out, d.suggestedFilename()); got.push(d.saveAs(f).then(() => console.log('saved', path.basename(f), fs.statSync(f).size))); });
    await v.press(p, W.save); await v.wait(1200); await shot(p, '4-save'); const t = Date.now();
    if (!await v.press(p, W.make)) await fail('nothing to press', p);
    // An iPhone that was switched on a moment ago still sets itself up, and on a slow Mac that takes most of the machine for some minutes.
    else if (!await v.where(p, W.give, BROWSER === 'iphone' ? 300000 : 120000)) await fail('NO FILE', p);
    else { console.log('file made in', Date.now() - t, 'ms'); await v.wait(600); await shot(p, '5-saved'); await v.press(p, W.give); await v.wait(3000); await Promise.all(got); if (!got.length && BROWSER !== 'iphone') await fail('nothing came down', p); }
    if (await p.evaluate(() => loud()) < .0005 && await v.sound(p, true, 3000) == null) await fail('the music has stopped', p);
  } catch (e) { bad++; console.log(e.message.slice(0, 600)); if (p) await v.shot(p, '9-stuck').catch(e => console.log(e.message.slice(0, 300))); } finally { await v.close(); }
  process.exit(bad || v.errors.length ? 1 : 0);
})();
