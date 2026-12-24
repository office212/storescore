// Does the page ask for its tiny file once for about every ten megabytes, with nothing about the visitor, and never outside of GitHub Pages? No browser needed.
// Usage: count.js
const file = require('url').pathToFileURL(require('path').join(__dirname, '../player/resources/count.mjs')).href;
(async () => {
  let look, asked = [], bad = 0, n = 0; const check = (what, ok, more = '') => { if (!ok) bad++; console.log(`${ok ? 'ok  ' : 'BAD '} ${what} ${more}`); };
  globalThis.PerformanceObserver = class { constructor(f) { look = f; } observe() { } };
  globalThis.fetch = async (url, how) => { asked.push([url, how]); };
  const load = async (hostname, pathname) => { look = null; asked = []; globalThis.location = { hostname, pathname }; await import(`${file}?${n++}`); };
  const bytes = (...all) => look({ getEntries: () => all.map(transferSize => ({ transferSize })) });

  let sum = 0; const visits = 1500;
  for (let i = 0; i < visits; i++) { await load('office212.github.io', '/storescore/app/abc/player/worker.mjs'); for (let k = 0; k < 70; k++) bytes(65536, 0); sum += asked.length; }
  const right = visits * 70 * 65536 / 10e6; check('visits of 4.6 megabytes count for what they are', Math.abs(sum - right) < .2 * right, `${sum}, should be about ${right.toFixed(0)}`);
  bytes(35e6); const [url, how] = asked.at(-1); check('several at once after a large file', asked.length >= 3, asked.length);
  check('the file of this month', url === `https://github.com/office212/storescore/releases/download/counter/${new Date().toISOString().slice(0, 7)}.txt`, url);
  check('nothing about the visitor', how.credentials === 'omit' && how.referrerPolicy === 'no-referrer' && !how.body && !how.headers && !url.includes('?'));
  globalThis.crossOriginIsolated = true; await load('office212.github.io', '/storescore/app/abc/'); bytes(35e6); check('a page that is set apart asks its service worker', /^file:.*\/counter\/\d{4}-\d\d\.txt$/.test(asked[0]?.[0]), asked[0]?.[0].slice(-28)); globalThis.crossOriginIsolated = false;
  for (const [host, path] of [['127.0.0.1', '/'], ['localhost', '/storescore/app/'], ['example.com', '/storescore/'], ['', 'blob:x'], ['office212.github.io', '/']]) { await load(host, path); check(`not on ${host || 'a page without an address'}${path}`, !look && !asked.length); }
  process.exit(bad ? 1 : 0);
})();
