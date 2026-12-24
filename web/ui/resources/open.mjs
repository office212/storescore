// Opens the page: looks whether this browser can run StoreScore, brings its parts, and starts it.
const he = (() => { try { const l = JSON.parse(localStorage.getItem('storescore.library') ?? '{}').data?.settings?.language; return l === 'HEBREW' || l !== 'ENGLISH' && /^(he|iw)/.test(new URLSearchParams(location.search).get('lang') ?? navigator.language); } catch (e) { return false; } })();
const words = he ? {
  old: 'הדפדפן הזה ישן מדי בשביל StoreScore. צריך כרום, אדג׳ או פיירפוקס עדכני, או ספארי 18.2 ומעלה. אפשר גם להוריד את האפליקציה החינמית.', app: 'להורדה',
  twice: 'StoreScore כבר פתוח בכרטיסייה אחרת.', here: 'להמשיך כאן', broken: 'הדף לא נטען. כדאי לבדוק את החיבור לאינטרנט ולנסות שוב.', again: 'לנסות שוב', away: 'StoreScore ממשיך בכרטיסייה אחרת.',
} : {
  old: 'This browser is too old for StoreScore. It needs a current Chrome, Edge or Firefox, or Safari 18.2 or newer. You can also get the free app.', app: 'Get the app',
  twice: 'StoreScore is already open in another tab.', here: 'Go on here', broken: 'The page did not load. Check the internet connection and try again.', again: 'Try again', away: 'StoreScore goes on in another tab.',
};
const $ = id => document.getElementById(id);
if (he) { document.documentElement.lang = 'he'; document.documentElement.dir = 'rtl'; }
const say = (text, label, act) => {
  let h = $('hello'); if (!h) { h = document.createElement('div'); h.id = 'hello'; h.innerHTML = '<p id="say"></p>'; document.body.append(h); }
  $('part')?.remove(); $('act')?.remove(); $('say').textContent = text;
  if (label) { const b = document.createElement('button'); b.id = 'act'; b.textContent = label; b.onclick = act; h.append(b); }
};
const again = () => location.reload();

// Kotlin needs garbage collection and exceptions of WebAssembly: a module of a few bytes that uses both.
const able = () => {
  try {
    return typeof AudioWorkletNode !== 'undefined' && WebAssembly.validate(new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 5, 1, 95, 1, 120, 0]))
      && WebAssembly.validate(new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 4, 1, 96, 0, 0, 3, 2, 1, 0, 10, 8, 1, 6, 0, 6, 64, 25, 11, 11]));
  } catch (e) { return false; }
};

/** Two pages would play over each other and overwrite what the other has saved. */
const alone = () => new Promise(ok => {
  if (!navigator.locks) return ok();
  const talk = new BroadcastChannel('storescore');
  const mine = () => { talk.onmessage = () => { say(words.away, words.here, again); dispatchEvent(new Event('pagehide')); location.replace('?away'); }; ok(); };
  const take = wait => navigator.locks.request('storescore', wait ? {} : { ifAvailable: true }, l => { if (!l) { say(words.twice, words.here, () => { talk.postMessage('away'); take(true); }); return; } mine(); return new Promise(() => { }); });
  if (new URLSearchParams(location.search).has('away')) { history.replaceState(null, '', location.pathname); say(words.away, words.here, () => { talk.postMessage('away'); take(true); }); } else take(false);
});

if (!able()) say(words.old, words.app, () => { location.href = `../?lang=${he ? 'he' : 'en'}#get`; });
else try {
  await alone();
  const page = await import('./page.mjs');
  $('part') && ($('part').value = .1);
  await page.load(new URL('app.bin', import.meta.url)); $('part') && ($('part').value = .4);
  await import('./screens.mjs');
  // From now on the page also opens without the internet.
  navigator.serviceWorker?.register('sw.js', { updateViaCache: 'none' }).catch(e => console.warn('offline', e.message));
} catch (e) { console.error(e); say(words.broken, words.again, again); }
