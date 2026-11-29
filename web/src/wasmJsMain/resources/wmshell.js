/*
 * The browser side of WM Chroma's web shell. The Kotlin side calls these functions through the
 * global `wmshell`; what needs promises, events or the browser's storage lives here.
 *
 * Storage. Palettes and history are one SQLite database, run in memory by sql.js. Its bytes are
 * kept in the Origin Private File System where the browser can write files there, otherwise in
 * IndexedDB (the choice is remembered). After each committed write the database is saved, 500 ms
 * after the last change and at most 3 s after the first, and again when the page is hidden.
 *
 * Tabs. A database in memory cannot be shared, so the tab holding the Web Lock
 * "wm-chroma-writer" runs the app. Another tab offers to take over: the owner saves, then
 * reloads, which passes the lock on. Browsers without Web Locks run the app in every tab, and
 * each reloads the others' saves unless it has unsaved changes of its own.
 *
 * Made from WM Calendar's wmcal.js, without its secrets, notifications and sign-in.
 */
(function () {
    'use strict';

    const wmshell = {};
    globalThis.wmshell = wmshell;

    const CHANNEL = 'wm-chroma';
    const LOCK = 'wm-chroma-writer';
    const IDB_NAME = 'wm-chroma';
    const DB_FILE = 'chroma.db';
    const STORE_CHOICE = 'wmchroma-db-store';
    const tabId = Math.random().toString(36).slice(2) + Date.now().toString(36);

    // ---- The loading screen ----

    let booted = false;

    function bootStatus(text, buttonLabel, onButton) {
        const status = document.getElementById('boot-status');
        const button = document.getElementById('boot-action');
        if (status) status.textContent = text;
        if (button) {
            if (buttonLabel) {
                button.textContent = buttonLabel;
                button.onclick = onButton;
                button.hidden = false;
            } else {
                button.hidden = true;
                button.onclick = null;
            }
        }
    }

    function bootMode(mode) {
        const boot = document.getElementById('boot');
        if (!boot) return;
        boot.classList.remove('waiting', 'failed');
        if (mode) boot.classList.add(mode);
    }

    /** Called once Compose is drawing: fades the loading screen out. */
    wmshell.booted = function () {
        booted = true;
        const boot = document.getElementById('boot');
        if (boot) {
            requestAnimationFrame(() => requestAnimationFrame(() => {
                boot.classList.add('done');
                setTimeout(() => boot.remove(), 400);
            }));
        }
        setTimeout(cacheLoadedFiles, 3000);
    };

    /** Called when the app could not start. */
    wmshell.bootFailed = function (message) {
        bootMode('failed');
        bootStatus('WM Chroma could not start: ' + message, 'Reload', () => location.reload());
    };

    // An error before the app draws is most often a browser without WebAssembly garbage
    // collection (Kotlin/Wasm needs it: Chrome and Edge 119, Firefox 120, Safari 18.2 or later).
    function earlyError(reason) {
        if (booted) return;
        const text = reason && reason.message ? reason.message : String(reason);
        console.error('WM Chroma:', reason);
        bootMode('failed');
        bootStatus('WM Chroma could not start (' + text + '). It needs a recent Chrome, Edge, Firefox or Safari.', 'Reload', () => location.reload());
    }
    window.addEventListener('error', (e) => earlyError(e.error || e.message));
    window.addEventListener('unhandledrejection', (e) => earlyError(e.reason));

    // ---- Messages to the Kotlin side ----

    // Handlers come from WebHost (setHandlers); what arrives before them waits here.
    let handlers = null;
    let queue = [];

    function emit(kind, ...args) {
        if (handlers && handlers[kind]) {
            try { handlers[kind](...args); } catch (e) { console.error('WM Chroma:', e); }
        } else {
            queue.push([kind, args]);
        }
    }

    /** file(name, type, latin1) and external(), another tab's save loaded. */
    wmshell.setHandlers = function (h) {
        handlers = h;
        const waiting = queue;
        queue = [];
        for (const [kind, args] of waiting) emit(kind, ...args);
    };

    // ---- Bytes between JavaScript and Kotlin ----
    // As a string with one character per byte: Kotlin/Wasm copies strings across in one go, where
    // a typed array would cross one element at a time.

    function toLatin1(bytes) {
        const parts = [];
        const step = 0x8000;
        for (let i = 0; i < bytes.length; i += step) {
            parts.push(String.fromCharCode.apply(null, bytes.subarray(i, i + step)));
        }
        return parts.join('');
    }

    function fromLatin1(text) {
        const bytes = new Uint8Array(text.length);
        for (let i = 0; i < text.length; i++) bytes[i] = text.charCodeAt(i) & 0xff;
        return bytes;
    }

    // ---- IndexedDB ----

    let idbPromise = null;

    function idb() {
        if (!idbPromise) {
            idbPromise = new Promise((resolve, reject) => {
                const open = indexedDB.open(IDB_NAME, 1);
                open.onupgradeneeded = () => {
                    const d = open.result;
                    for (const name of ['files']) {
                        if (!d.objectStoreNames.contains(name)) d.createObjectStore(name);
                    }
                };
                open.onsuccess = () => resolve(open.result);
                open.onerror = () => reject(open.error);
                open.onblocked = () => reject(new Error('the browser\'s storage is busy in another tab'));
            });
            idbPromise.catch(() => { idbPromise = null; });
        }
        return idbPromise;
    }

    function idbGet(store, key) {
        return idb().then((d) => new Promise((resolve, reject) => {
            const request = d.transaction(store, 'readonly').objectStore(store).get(key);
            request.onsuccess = () => resolve(request.result);
            request.onerror = () => reject(request.error);
        }));
    }

    function idbWrite(store, change) {
        return idb().then((d) => new Promise((resolve, reject) => {
            const t = d.transaction(store, 'readwrite', { durability: 'strict' });
            change(t.objectStore(store));
            t.oncomplete = () => resolve();
            t.onerror = () => reject(t.error);
            t.onabort = () => reject(t.error || new Error('storage write aborted'));
        }));
    }

    const idbPut = (store, key, value) => idbWrite(store, (s) => s.put(value, key));
    const idbDelete = (store, key) => idbWrite(store, (s) => s.delete(key));

    // ---- The database file: OPFS or IndexedDB ----

    function opfsUsable() {
        return !!(navigator.storage && navigator.storage.getDirectory &&
            self.FileSystemFileHandle && FileSystemFileHandle.prototype.createWritable);
    }

    function storeChoice() {
        let choice = null;
        try { choice = localStorage.getItem(STORE_CHOICE); } catch (e) { /* storage blocked */ }
        if (choice === 'opfs' && !opfsUsable()) choice = 'idb';
        return choice || (opfsUsable() ? 'opfs' : 'idb');
    }

    async function opfsHandle(create) {
        const dir = await navigator.storage.getDirectory();
        return dir.getFileHandle(DB_FILE, { create: create });
    }

    async function opfsRead() {
        let handle;
        try {
            handle = await opfsHandle(false);
        } catch (e) {
            if (e && e.name === 'NotFoundError') return null;
            throw e;
        }
        const file = await handle.getFile();
        return file.size ? new Uint8Array(await file.arrayBuffer()) : null;
    }

    async function opfsWrite(bytes) {
        const handle = await opfsHandle(true);
        // A writable writes to a side file and replaces the real one on close, so a save cut
        // short leaves the last whole copy in place.
        const writable = await handle.createWritable();
        try {
            await writable.write(bytes);
            await writable.close();
        } catch (e) {
            try { await writable.abort(); } catch (ignored) { /* already closed */ }
            throw e;
        }
    }

    async function readFile() {
        if (storeChoice() === 'opfs') {
            const bytes = await opfsRead();
            if (bytes) return bytes;
        }
        const kept = await idbGet('files', DB_FILE);
        return kept ? new Uint8Array(kept) : null;
    }

    async function writeFile(bytes) {
        const choice = storeChoice();
        if (choice === 'opfs') {
            await opfsWrite(bytes);
        } else {
            // A view over a larger buffer would store the whole buffer.
            const exact = bytes.byteLength === bytes.buffer.byteLength ? bytes : bytes.slice();
            await idbPut('files', DB_FILE, exact);
        }
        try { localStorage.setItem(STORE_CHOICE, choice); } catch (e) { /* storage blocked */ }
    }

    // ---- Tabs ----

    const channel = ('BroadcastChannel' in self) ? new BroadcastChannel(CHANNEL) : null;
    // 'writer': this tab holds the lock. 'shared': no Web Locks, every tab writes. null: waiting.
    let role = null;
    let handingOver = false;

    function post(message) {
        if (!channel) return;
        try { channel.postMessage(message); } catch (e) { /* channel closed */ }
    }

    if (channel) {
        channel.onmessage = (event) => {
            const m = event.data || {};
            if (m.from === tabId) return;
            if (m.type === 'claim' && role === 'writer') handOver();
            else if (m.type === 'saved' && role === 'shared') reloadFromStorage();
        };
    }

    async function handOver() {
        if (handingOver) return;
        handingOver = true;
        try { await flush(); } catch (e) { console.error('WM Chroma: saving before handing over failed', e); }
        location.reload();
    }

    function showWaiting() {
        bootMode('waiting');
        bootStatus('WM Chroma is open in another tab.', 'Use it here', () => {
            post({ type: 'claim', from: tabId });
            bootStatus('Moving your palettes to this tab');
        });
    }

    function claimWriter() {
        if (!(navigator.locks && navigator.locks.request)) {
            role = 'shared';
            return Promise.resolve();
        }
        return new Promise((resolve, reject) => {
            // The lock is held until this promise settles, which is never: until the tab closes.
            const hold = () => {
                role = 'writer';
                resolve();
                return new Promise(() => {});
            };
            navigator.locks.request(LOCK, { ifAvailable: true }, (lock) => {
                if (lock) return hold();
                showWaiting();
                navigator.locks.request(LOCK, () => {
                    bootMode(null);
                    bootStatus('Opening your palettes');
                    return hold();
                }).catch(reject);
                return undefined;
            }).catch(reject);
        });
    }

    // ---- sql.js ----

    let SQL = null;
    let db = null;
    let opening = null;

    function loadSqlJs() {
        if (typeof initSqlJs !== 'function') return Promise.reject(new Error('sql-wasm.js did not load'));
        return initSqlJs({ locateFile: (file) => new URL(file, document.baseURI).href });
    }

    async function openDatabase(bytes) {
        if (!bytes) return new SQL.Database();
        let candidate = null;
        try {
            candidate = new SQL.Database(bytes);
            candidate.exec('PRAGMA schema_version');
            return candidate;
        } catch (e) {
            // Not a database any more. Keep the bytes aside rather than lose them, and start over.
            console.error('WM Chroma: the saved database could not be read; kept as a copy', e);
            if (candidate) try { candidate.close(); } catch (ignored) { /* never opened */ }
            await idbPut('files', DB_FILE + '.unreadable-' + Date.now(), bytes.slice()).catch(() => {});
            return new SQL.Database();
        }
    }

    /** Waits to own the database, starts sql.js and opens the saved database. */
    wmshell.openDb = function () {
        if (!opening) {
            opening = (async () => {
                bootStatus('Opening your palettes');
                await claimWriter();
                SQL = await loadSqlJs();
                db = await openDatabase(await readFile());
                if (navigator.storage && navigator.storage.persist) {
                    // Asks the browser not to clear the site's storage when space runs low.
                    navigator.storage.persist().catch(() => {});
                }
            })();
        }
        return opening;
    };

    const BIG = { useBigInt: true };
    const MAX_SAFE = BigInt(Number.MAX_SAFE_INTEGER);
    const MIN_SAFE = -MAX_SAFE;

    // Integers come back as BigInt (useBigInt), so none loses precision on the way; those a JS
    // number holds exactly go on as numbers, the rest as their digits.
    function cell(value) {
        if (typeof value === 'bigint') return (value >= MIN_SAFE && value <= MAX_SAFE) ? Number(value) : value.toString();
        return value;
    }

    function run(sql, args, collect) {
        if (!db) throw new Error('the database is not open');
        const statement = db.prepare(sql);
        try {
            if (args && args.length) statement.bind(args);
            const rows = collect ? [] : null;
            while (statement.step()) {
                if (rows) rows.push(statement.get(null, BIG).map(cell));
            }
            return rows;
        } finally {
            statement.free();
        }
    }

    function errorText(e) {
        return e && e.message ? e.message : String(e);
    }

    /** Runs one statement. Null, or the error's text. */
    wmshell.sqlExec = function (sql, args) {
        try {
            run(sql, args, false);
            return null;
        } catch (e) {
            return errorText(e);
        }
    };

    /** Runs an INSERT: { id: the new row id as text } or { err }. */
    wmshell.sqlInsert = function (sql, args) {
        try {
            run(sql, args, false);
            const rows = run('SELECT last_insert_rowid()', null, true);
            return { id: String(rows[0][0]) };
        } catch (e) {
            return { err: errorText(e) };
        }
    };

    /** Runs a query: { rows: [[cell, ...], ...] } or { err }. */
    wmshell.sqlQuery = function (sql, args) {
        try {
            return { rows: run(sql, args, true) };
        } catch (e) {
            return { err: errorText(e) };
        }
    };

    // ---- Saving ----

    let dirty = false;
    let firstDirty = 0;
    let saveTimer = 0;
    let chain = Promise.resolve();

    /** A write was committed: save soon. */
    wmshell.dbChanged = function () {
        dirty = true;
        const now = Date.now();
        if (!firstDirty) firstDirty = now;
        clearTimeout(saveTimer);
        saveTimer = setTimeout(flush, Math.max(0, Math.min(500, 3000 - (now - firstDirty))));
    };

    function flush() {
        clearTimeout(saveTimer);
        saveTimer = 0;
        chain = chain.then(saveNow, saveNow);
        return chain;
    }

    async function saveNow() {
        if (!dirty || !db || (role !== 'writer' && role !== 'shared')) return;
        dirty = false;
        firstDirty = 0;
        // Sql calls are synchronous and the page has one thread, so no transaction is open here.
        const bytes = db.export();
        try {
            await writeFile(bytes);
            post({ type: 'saved', from: tabId });
        } catch (e) {
            console.error('WM Chroma: saving the database failed; trying again shortly', e);
            dirty = true;
            if (!firstDirty) firstDirty = Date.now();
            clearTimeout(saveTimer);
            saveTimer = setTimeout(flush, 10000);
        }
    }

    // A page being hidden may never come back (a phone closes it, the person closes the tab).
    document.addEventListener('visibilitychange', () => {
        if (document.visibilityState === 'hidden' && dirty) flush();
    });
    window.addEventListener('pagehide', () => {
        if (dirty) flush();
    });

    async function reloadFromStorage() {
        if (!SQL || !db || dirty) return;
        let next;
        try {
            const bytes = await readFile();
            if (!bytes || dirty) return;
            next = new SQL.Database(bytes);
            next.exec('PRAGMA schema_version');
        } catch (e) {
            console.error('WM Chroma: reading another tab\'s save failed', e);
            if (next) try { next.close(); } catch (ignored) { /* never opened */ }
            return;
        }
        // A write may have come in while the file was read; then this tab's copy wins.
        if (dirty) {
            next.close();
            return;
        }
        const old = db;
        db = next;
        try { old.close(); } catch (e) { /* already closed */ }
        emit('external');
    }

    // ---- Files ----

    async function readPicked(file) {
        return { name: file.name, type: file.type || '', data: toLatin1(new Uint8Array(await file.arrayBuffer())) };
    }

    /** Lets the person pick files: [{ name, type, data }], empty when they cancel. */
    wmshell.openFiles = function (accept, multiple) {
        return new Promise((resolve) => {
            const input = document.createElement('input');
            input.type = 'file';
            if (accept) input.accept = accept;
            input.multiple = !!multiple;
            input.style.display = 'none';
            let done = false;
            const finish = async (files) => {
                if (done) return;
                done = true;
                window.removeEventListener('focus', onFocus);
                input.remove();
                try {
                    resolve(await Promise.all(files.map(readPicked)));
                } catch (e) {
                    console.error('WM Chroma: a file could not be read', e);
                    resolve([]);
                }
            };
            input.addEventListener('change', () => finish(Array.from(input.files || [])));
            input.addEventListener('cancel', () => finish([]));
            // Browsers that send no cancel event for a file picker: the page gets the focus back
            // when the picker closes, and a pick would have come in by then.
            const onFocus = () => setTimeout(() => {
                if (!done && !(input.files && input.files.length)) finish([]);
            }, 2000);
            window.addEventListener('focus', onFocus);
            document.body.appendChild(input);
            input.click();
        });
    };

    /** Offers bytes (as latin1 text) as a download. */
    wmshell.saveFile = function (name, type, data) {
        try {
            const blob = new Blob([fromLatin1(data)], { type: type || 'application/octet-stream' });
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = name;
            a.style.display = 'none';
            document.body.appendChild(a);
            a.click();
            a.remove();
            setTimeout(() => URL.revokeObjectURL(url), 60000);
            return Promise.resolve(true);
        } catch (e) {
            console.error('WM Chroma: the download failed', e);
            return Promise.resolve(false);
        }
    };

    wmshell.openUrl = function (url) {
        window.open(url, '_blank', 'noopener,noreferrer');
    };

    wmshell.copyText = function (text) {
        const fallback = () => {
            const area = document.createElement('textarea');
            area.value = text;
            area.setAttribute('readonly', '');
            area.style.position = 'fixed';
            area.style.opacity = '0';
            document.body.appendChild(area);
            area.select();
            try { document.execCommand('copy'); } catch (e) { /* nothing more to try */ }
            area.remove();
        };
        if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).catch(fallback);
        else fallback();
    };

    /** The clipboard's text, or null. The browser may ask the person first. */
    wmshell.pasteText = async function () {
        try {
            return await navigator.clipboard.readText();
        } catch (e) {
            return null;
        }
    };

    // ---- Colours from the screen ----

    wmshell.canPickColour = () => 'EyeDropper' in self;

    /** The colour the person points at, as hex, or null when they cancel. */
    wmshell.pickColour = async function () {
        try {
            return (await new EyeDropper().open()).sRGBHex;
        } catch (e) {
            if (e && e.name === 'AbortError') return null;
            throw e;
        }
    };

    // ---- Files kept beside the database, and files shipped with the app ----

    /** A kept file as latin1 text, or null. */
    wmshell.readKept = async function (name) {
        const kept = await idbGet('files', 'kept/' + name);
        return kept ? toLatin1(new Uint8Array(kept)) : null;
    };

    /** Keeps a file, given as latin1 text; null removes it. */
    wmshell.keep = async function (name, data) {
        if (data === null) await idbDelete('files', 'kept/' + name);
        else await idbPut('files', 'kept/' + name, fromLatin1(data));
        return null;
    };

    /** A file shipped with the app as latin1 text, or null. */
    wmshell.asset = async function (name) {
        try {
            const response = await fetch('assets/' + name);
            return response.ok ? toLatin1(new Uint8Array(await response.arrayBuffer())) : null;
        } catch (e) {
            return null;
        }
    };

    // ---- Service worker ----

    wmshell.registerServiceWorker = function () {
        if (!('serviceWorker' in navigator)) return;
        navigator.serviceWorker.register('sw.js', { scope: './' }).catch((e) => console.warn('WM Chroma: no service worker, so no offline copy', e));
    };

    // The first visit loads the app before the service worker runs, so the worker never saw
    // the app's files: hand it the list of what loaded, for the offline copy.
    function cacheLoadedFiles() {
        if (!('serviceWorker' in navigator) || !self.performance || !performance.getEntriesByType) return;
        const urls = performance.getEntriesByType('resource')
            .map((entry) => entry.name)
            .filter((url) => url.startsWith(location.origin + '/') && url.indexOf('?') < 0);
        navigator.serviceWorker.ready.then((reg) => {
            if (reg.active) reg.active.postMessage({ type: 'cache', urls: urls });
        }).catch(() => {});
    }

    // ---- Files opened with the installed app ----

    if ('launchQueue' in self && self.launchQueue && launchQueue.setConsumer) {
        launchQueue.setConsumer(async (params) => {
            for (const handle of (params.files || [])) {
                try {
                    const file = await handle.getFile();
                    emit('file', file.name, file.type || '', toLatin1(new Uint8Array(await file.arrayBuffer())));
                } catch (e) {
                    console.error('WM Chroma: an opened file could not be read', e);
                }
            }
        });
    }
})();
