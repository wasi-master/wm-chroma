/*
 * The web app was at / for a few minutes before it moved to /app/. Its service worker from then
 * checks this address for a new version, and this one deletes the old copy and removes itself.
 * No page registers it.
 */
'use strict';

self.addEventListener('install', () => self.skipWaiting());

self.addEventListener('activate', (event) => {
    event.waitUntil(caches.delete('wm-chroma-v1').then(() => self.registration.unregister()));
});
