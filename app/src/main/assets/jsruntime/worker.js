// Runs inside a Web Worker of the shared hidden WebView. Gives the scripts the bare V8-like global they were written for:
// no DOM, no location/navigator (the solver's polyfill makes its own), and no network APIs. Globals persist between calls.
(function () {
    function defineHidden(name, value) {
        try {
            Object.defineProperty(self, name, { value: value, writable: true, configurable: true });
        } catch (e) {
            try { self[name] = value; } catch (e2) {}
        }
    }

    defineHidden('window', undefined);
    defineHidden('location', undefined);
    defineHidden('navigator', undefined);
    defineHidden('fetch', undefined);
    defineHidden('XMLHttpRequest', undefined);
    defineHidden('importScripts', undefined);
    defineHidden('WebSocket', undefined);
    defineHidden('EventSource', undefined);
    defineHidden('Worker', undefined);
    defineHidden('SharedWorker', undefined);
    defineHidden('BroadcastChannel', undefined);
    defineHidden('indexedDB', undefined);
    defineHidden('caches', undefined);
    defineHidden('WebTransport', undefined);

    function sendValue(token, value) {
        var message = { token: token, ok: true };
        if (value === undefined || value === null) {
            message.kind = 'empty';
        } else if (typeof value === 'string') {
            message.kind = 'string';
            message.value = value;
        } else if (typeof value === 'number' || typeof value === 'boolean') {
            message.kind = 'string';
            message.value = String(value);
        } else {
            message.kind = 'json';
            message.value = JSON.stringify(value);
        }
        self.postMessage(message);
    }

    function sendError(token, error) {
        self.postMessage({
            token: token,
            ok: false,
            error: String(error),
            stack: error && error.stack ? String(error.stack) : ''
        });
    }

    self.onmessage = function (event) {
        var message = event.data || {};
        var token = message.token;
        try {
            if (message.op === 'eval') {
                sendValue(token, (0, eval)(message.code));
            } else if (message.op === 'evalWithGlobal') {
                var value;
                var error = null;
                try {
                    globalThis[message.name] = message.value;
                    value = (0, eval)(message.code);
                } catch (e) {
                    error = e;
                } finally {
                    try { globalThis[message.name] = undefined; } catch (e) {}
                }
                if (error !== null) sendError(token, error); else sendValue(token, value);
            } else if (message.op === 'setGlobal') {
                globalThis[message.name] = message.value;
                sendValue(token, undefined);
            } else if (message.op === 'clearGlobal') {
                globalThis[message.name] = undefined;
                sendValue(token, undefined);
            } else if (message.op === 'takeGlobal') {
                var taken;
                var takeError = null;
                try {
                    taken = globalThis[message.name];
                } catch (e) {
                    takeError = e;
                } finally {
                    try { globalThis[message.name] = undefined; } catch (e) {}
                }
                if (takeError !== null) sendError(token, takeError);
                else sendValue(token, typeof taken === 'string' ? taken : undefined);
            } else {
                sendError(token, new Error('Unknown operation: ' + message.op));
            }
        } catch (e) {
            sendError(token, e);
        }
    };
})();
