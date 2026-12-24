// Keeps the page itself on this device, so that it opens without the internet. The recordings are kept elsewhere: see player/glue.mjs.
// The build fills in the folder of this version and what lies in it.
const here = 'HERE', files = FILES;

// The first one begins at once, because Safari has to start the page anew under it before it loads anything. What is to be kept waits until the page asks for
// it, which it does once it has its own.
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('message', e => { if (e.data === 'keep') e.waitUntil(keeping ??= keep().finally(() => { keeping = null; })); });

let keeping = null;
/**
 * The page comes last: without the internet a version opens only if all of it is here. Until then the one before this goes on, because Firefox breaks off
 * whatever is on its way through a script that is replaced.
 */
const keep = async () => {
  const c = await caches.open(here); if (await c.match('./')) return void self.skipWaiting();
  const page = await fetch('./', { cache: 'no-store' });
  // Another version may have been published just now. Then this one is not worth keeping.
  if (!page.ok || !(await page.clone().text()).includes(here)) return void await caches.delete(here);
  for (const f of files) if (!await c.match(here + '/' + f)) await c.add(here + '/' + f);
  await c.put('./', page); self.skipWaiting();
  // The version before this one stays: a page that has been open for days may still need something of it.
  for (const old of (await caches.keys()).slice(0, -2)) await caches.delete(old);
};
const kept = async what => { for (const name of (await caches.keys()).reverse()) { const r = await (await caches.open(name)).match(what, { ignoreSearch: true }); if (r) return r; } };

/** Safari lets the threads of a page share memory only if the page was sent with these two lines, and the server does not send them. See speaker.mjs. */
const SAFARI = /AppleWebKit/.test(navigator.userAgent) && !/Chrom|Android/.test(navigator.userAgent);
const apart = r => {
  if (!SAFARI || !r?.ok) return r;
  const h = new Headers(r.headers); h.set('Cross-Origin-Opener-Policy', 'same-origin'); h.set('Cross-Origin-Embedder-Policy', 'require-corp');
  return new Response(r.body, { status: r.status, statusText: r.statusText, headers: h });
};

/** The tiny file of player/count.mjs, for a page that is set apart by those two lines and may not ask for it itself. */
const counted = month => fetch(`https://github.com/${location.hostname.split('.')[0]}/${location.pathname.split('/')[1]}/releases/download/counter/${month}`, { mode: 'no-cors', credentials: 'omit', referrerPolicy: 'no-referrer', cache: 'no-store' })
  .then(() => new Response(null, { status: 204 }), () => Response.error());

self.addEventListener('fetch', e => {
  const u = new URL(e.request.url), month = /\/counter\/(\d{4}-\d\d\.txt)$/.exec(u.pathname)?.[1];
  if (e.request.method !== 'GET' || u.origin !== location.origin) return;
  if (month) e.respondWith(counted(month));
  else if (e.request.mode === 'navigate') e.respondWith((async () => {
    const late = new Promise((_, no) => setTimeout(no, 5000));
    try { const r = await Promise.race([fetch(e.request), late]); if (r.ok || r.type === 'opaqueredirect') return r; throw r; } catch (x) { return await kept('./') ?? (x instanceof Response ? x : fetch(e.request)); }
  })().then(apart));
  else if (/\/[0-9a-f]{12}\//.test(u.pathname)) e.respondWith(kept(e.request).then(r => r ?? fetch(e.request)).then(apart));
});
