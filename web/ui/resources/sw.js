// Keeps the page itself on this device, so that it opens without the internet. The recordings are kept elsewhere: see player/glue.mjs.
// The build fills in the folder of this version and what lies in it.
const here = 'HERE', files = FILES;

self.addEventListener('install', e => e.waitUntil((async () => {
  const c = await caches.open(here), page = await fetch('./', { cache: 'no-store' });
  // Another version may have been published just now. Then this one is not worth keeping.
  if (!page.ok || !(await page.clone().text()).includes(here)) { await caches.delete(here); throw new Error('not this version'); }
  await c.addAll(files.map(f => here + '/' + f)); await c.put('./', page); await self.skipWaiting();
})()));

// The version before this one stays: a page that has been open for days may still need something of it.
self.addEventListener('activate', e => e.waitUntil((async () => { for (const old of (await caches.keys()).slice(0, -2)) await caches.delete(old); await self.clients.claim(); })()));

const kept = async what => { for (const name of (await caches.keys()).reverse()) { const r = await (await caches.open(name)).match(what, { ignoreSearch: true }); if (r) return r; } };
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url);
  if (e.request.method !== 'GET' || u.origin !== location.origin) return;
  if (e.request.mode === 'navigate') e.respondWith((async () => {
    const late = new Promise((_, no) => setTimeout(no, 5000));
    try { const r = await Promise.race([fetch(e.request), late]); if (r.ok || r.type === 'opaqueredirect') return r; throw r; } catch (x) { return await kept('./') ?? (x instanceof Response ? x : fetch(e.request)); }
  })());
  else if (/\/[0-9a-f]{12}\//.test(u.pathname)) e.respondWith(kept(e.request).then(r => r ?? fetch(e.request)));
});
