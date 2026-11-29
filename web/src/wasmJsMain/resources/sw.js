/*
 * WM Chroma's service worker: an offline copy of the app's files.
 *
 * Files come from the network first, so a new version shows up on the next load, and from the
 * cache when the network fails. Only the app is handled. The share page (/p), the privacy page
 * and /.well-known go straight to the network, so an offline visit to one of them never shows
 * the app instead. Palettes are not here; the page keeps them in its own storage.
 */
'use strict';

const CACHE = 'wm-chroma-v1';
const SHELL = ['./', 'manifest.webmanifest', 'wmshell.js', 'wmchroma.js', 'sql-wasm.js', 'sql-wasm.wasm', 'icon.svg',
    'assets/colornames.bin', 'assets/xkcdnames.txt', 'assets/symbols.ttf'];
const PAGES = /^\/(p|p\.html|privacy|\.well-known)(\/|$)/;

self.addEventListener('install', (event) => {
    event.waitUntil(
        caches.open(CACHE)
            .then((cache) => Promise.all(SHELL.map((url) => cache.add(url).catch(() => {}))))
            .then(() => self.skipWaiting()),
    );
});

self.addEventListener('activate', (event) => {
    event.waitUntil(
        caches.keys()
            .then((keys) => Promise.all(keys.filter((k) => k.startsWith('wm-chroma-') && k !== CACHE).map((k) => caches.delete(k))))
            .then(() => self.clients.claim()),
    );
});

function ours(url) {
    return url.origin === self.location.origin && !url.search && !PAGES.test(url.pathname);
}

async function networkFirst(request) {
    const cache = await caches.open(CACHE);
    try {
        const response = await fetch(request);
        if (response.ok && response.type === 'basic') cache.put(request, response.clone()).catch(() => {});
        return response;
    } catch (error) {
        const hit = await cache.match(request);
        if (hit) return hit;
        throw error;
    }
}

self.addEventListener('fetch', (event) => {
    if (event.request.method !== 'GET' || !ours(new URL(event.request.url))) return;
    event.respondWith(networkFirst(event.request));
});

// The first visit loads the app before this worker runs, so the page lists what it loaded.
self.addEventListener('message', (event) => {
    const m = event.data || {};
    if (m.type !== 'cache' || !Array.isArray(m.urls)) return;
    event.waitUntil(caches.open(CACHE).then((cache) => Promise.all(m.urls.map((href) => {
        let url;
        try { url = new URL(href); } catch (e) { return null; }
        if (!ours(url)) return null;
        return cache.match(url.href).then((hit) => hit || cache.add(url.href)).catch(() => {});
    }))));
});
