importScripts("./offline-assets.js");

const CACHE = "edels-sport-preview-" + self.edelsOfflineVersion;
const ROOT = new URL("./", self.location.href);
const FILES = new Set(self.edelsOfflineFiles.map(path => new URL(path, ROOT).pathname));

self.addEventListener("install", event => {
    event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(self.edelsOfflineFiles)));
});

self.addEventListener("activate", event => {
    event.waitUntil((async () => {
        const previous = await caches.keys();
        await Promise.all(previous.filter(name => name.startsWith("edels-sport-preview-") && name !== CACHE)
            .map(name => caches.delete(name)));
        await self.clients.claim();
    })());
});

self.addEventListener("fetch", event => {
    const request = event.request;
    const url = new URL(request.url);
    if (request.method !== "GET" || url.origin !== ROOT.origin || !url.pathname.startsWith(ROOT.pathname)) return;
    if (request.mode !== "navigate" && !FILES.has(url.pathname)) return;
    event.respondWith((async () => {
        const cache = await caches.open(CACHE);
        if (request.mode === "navigate") {
            try {
                const response = await fetch(request);
                if (response.ok) return response;
            } catch { /* The shell is already installed in this cache. */ }
            return (await cache.match("./index.html")) || Response.error();
        }
        return (await cache.match(request, { ignoreSearch: true })) || fetch(request);
    })());
});
