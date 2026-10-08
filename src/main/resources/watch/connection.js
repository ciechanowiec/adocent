// Each connection receives the complete current state. Reopening after a hidden page returns
// therefore catches up even when its old connection appeared open throughout the interruption.
export function subscribed(received, connected) {
    var RETRY_MS = 1000;
    var source = null;
    var retry = null;
    var closed = false;

    function open() {
        if (closed) {
            return;
        }
        window.clearTimeout(retry);
        if (source) {
            source.close();
        }
        var next = new EventSource('/_adocent/events');
        source = next;
        next.addEventListener('state', function (event) {
            if (source === next && !closed) {
                connected(true);
                received(JSON.parse(event.data));
            }
        });
        next.onerror = function () {
            if (source !== next || closed) {
                return;
            }
            connected(false);
            // EventSource retries a dropped stream itself. A terminal transport failure needs
            // a new source, but neither kind of failure says that the watch run has stopped.
            if (next.readyState === EventSource.CLOSED) {
                retry = window.setTimeout(open, RETRY_MS);
            }
        };
    }

    function visible() {
        if (!document.hidden) {
            open();
        }
    }

    function restored(event) {
        if (event.persisted) {
            open();
        }
    }

    function close() {
        closed = true;
        window.clearTimeout(retry);
        source.close();
        document.removeEventListener('visibilitychange', visible);
        window.removeEventListener('pageshow', restored);
        window.removeEventListener('online', open);
    }

    document.addEventListener('visibilitychange', visible);
    window.addEventListener('pageshow', restored);
    window.addEventListener('online', open);
    open();
    return { close: close };
}
