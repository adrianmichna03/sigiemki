/* Zawsze najnowsza wersja z internetu, a bez internetu (albo gdy trwa to za długo) ostatnia zapisana. */
const C = 'sigiemki';
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url), own = u.origin === location.origin;
  if (e.request.method !== 'GET' || !(own || ['www.gstatic.com', 'fonts.gstatic.com', 'fonts.googleapis.com'].includes(u.hostname))) return;
  const fixed = u.hostname.endsWith('gstatic.com'); // te pliki mają wersję w adresie i nigdy się nie zmieniają
  const key = own ? u.origin + u.pathname : e.request;
  e.respondWith((async () => {
    const c = await caches.open(C), old = await c.match(key);
    if (fixed && old) return old;
    const net = (own ? fetch(u.href, { cache: 'no-cache' }) : fetch(e.request)).then(r => { if (r.ok || r.type === 'opaque') c.put(key, r.clone()); return r; });
    if (!old) return net;
    return Promise.race([net.catch(() => old), new Promise(done => setTimeout(() => done(old.clone()), 4000))]);
  })());
});
