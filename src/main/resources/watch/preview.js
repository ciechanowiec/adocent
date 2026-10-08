import { linked } from './navigation.js';
import { subscribed } from './connection.js';

// The page that holds a preview kept current by adocent watch.
//
// Each rendering is loaded into a frame of its own, out of sight behind the one shown, with its
// images and its own scripts, and it is shown only once it is laid out. The block at the top of the
// screen is then found again in the new rendering by its text, and the new rendering is scrolled so
// that block keeps its place on the screen. Updating the shown page in place would fight the scripts
// a rendering carries, which rebuild parts of the page after it loads.
//
// Every block of a rendering carries a role naming the source line it was converted from, which is
// how a finding is pinned on the block holding its line and how a changed block is told apart from
// an unchanged one.
(function () {
    'use strict';

    var MARK_SELECTOR = '[class*="adocent-mark-"]';
    var MARK_PATTERN = /(?:^|\s)adocent-mark-(\d+)(?:\s|$)/;
    // Text a rendering generates rather than the author writes: section and footnote numbers, and
    // the markers this page adds. A change limited to these tints nothing.
    var GENERATED = '.adnum, .adfn-num, sup.footnote, sup.footnoteref, #adocent-markers, adocent-overlay';
    var HEADING = /^H[1-6]$/;
    var LEADING_NUMBER = /^\s*(?:\d+\.)+\s*/;
    var SECTION = /(?:^|\s)sect\d(?:\s|$)/;
    var HEADING_CHILD = ':scope > h1, :scope > h2, :scope > h3, :scope > h4, :scope > h5, :scope > h6';
    var MARKER_GAP_PX = 10;
    var MARKER_EDGE_PX = 18;
    var MARKER_DROP_PX = 3;
    var FRAME_STYLE = [
        '.adocent-changed { animation: adocent-tint 2s ease-out; }',
        '@keyframes adocent-tint {',
        '  from { background-color: rgba(255, 214, 10, 0.42); }',
        '  to { background-color: rgba(255, 214, 10, 0); }',
        '}',
        '#adocent-markers { position: absolute; top: 0; left: 0; width: 0; height: 0; z-index: 2147483000; }',
        '.adocent-marker { position: absolute; width: 14px; height: 14px; margin: 0; padding: 0;',
        '  border: 2px solid #ffffff; border-radius: 50%; box-shadow: 0 0 0 1px rgba(0, 0, 0, 0.25);',
        '  cursor: pointer; }',
        '.adocent-marker-error { background: #d93025; }',
        '.adocent-marker-warning { background: #e8a200; }',
        '#adocent-markers.adocent-stale .adocent-marker { opacity: 0.35; }'
    ].join('\n');
    // The element holding the badge and the panel is placed in a rendering, whose stylesheet could
    // otherwise move or hide it; inline important declarations outrank every rule of that sheet.
    var OVERLAY_STYLE = 'all: initial !important; position: fixed !important; top: 0 !important;'
        + ' left: 0 !important; width: 0 !important; height: 0 !important; z-index: 2147483647 !important;';
    var TRANSPARENT = /^(?:transparent|rgba\(.*,\s*0\))$/;
    // Only the shape of the figures is taken from a rendering; their spacing is the overlay's own.
    var FIGURES = /\b(?:lining|oldstyle)-nums\b/;

    var frames = [byId('adocent-frame-a'), byId('adocent-frame-b')];
    var message = byId('adocent-message');
    var badge = byId('adocent-badge');
    var panel = byId('adocent-panel');
    var panelTitle = byId('adocent-panel-title');
    var list = byId('adocent-findings');
    var overlay = overlaid();

    var shown = -1;
    var shownUpdate = null;
    var loading = null;
    var state = null;
    var stopped = false;
    var connected = false;
    var located = { update: null, byPath: {} };

    function byId(id) {
        return document.getElementById(id);
    }

    // ---------------------------------------------------------------- the overlay

    // The badge and the panel go into a shadow root that follows the shown rendering, where the
    // fonts the document loads are at hand and the document's own rules don't apply. The shadow
    // root carries the stylesheet of this page, of which only the overlay rules match anything
    // there. The sheet is read as written: rules serialized back from a loaded sheet lose a
    // shorthand holding a variable when a longhand follows it. The overlay stays hidden until then.
    function overlaid() {
        var host = document.createElement('adocent-overlay');
        host.setAttribute('style', OVERLAY_STYLE);
        var root = host.attachShadow({ mode: 'open' });
        var style = document.createElement('style');
        style.textContent = '* { visibility: hidden; }';
        // One surface: the panel opens above the badge, which then closes it as the panel's foot.
        var dock = document.createElement('div');
        dock.className = 'adocent-dock';
        dock.append(panel, badge);
        root.append(style, dock);
        document.body.appendChild(host);
        fetch('/_adocent/preview.css')
            .then(function (response) {
                return response.text();
            })
            .then(function (rules) {
                style.textContent = rules;
            });
        return host;
    }

    function homed(doc) {
        doc.body.appendChild(overlay);
        themed(doc);
    }

    // Hands the overlay the fonts and colors of a rendering, read from what the rendering shows
    // rather than from how its stylesheet names them, since every project brings its own sheet.
    function themed(doc) {
        var win = doc.defaultView;
        var body = win.getComputedStyle(doc.body);
        var heading = preferred(doc, ['#content h2', '#content h3', 'h1']);
        var code = preferred(doc, ['#content code', 'code']);
        var link = preferred(doc, ['#content p a[href]:not(.anchor)', '#content a[href]:not(.anchor)']);
        var tokens = {
            '--adocent-doc-font': body.fontFamily,
            '--adocent-doc-figures': (FIGURES.exec(body.fontVariantNumeric) || [''])[0],
            '--adocent-doc-heading-font': heading ? win.getComputedStyle(heading).fontFamily : '',
            '--adocent-doc-mono-font': code ? win.getComputedStyle(code).fontFamily : '',
            '--adocent-doc-ink': body.color,
            '--adocent-doc-canvas': canvasOf(doc),
            '--adocent-doc-accent': link ? win.getComputedStyle(link).color : ''
        };
        Object.keys(tokens).forEach(function (name) {
            if (tokens[name]) {
                overlay.style.setProperty(name, tokens[name]);
            } else {
                overlay.style.removeProperty(name);
            }
        });
    }

    // The first element matching the earliest selector that matches any, unlike a selector list,
    // which yields whichever match comes first in the document, such as a link in the header.
    function preferred(doc, selectors) {
        for (var index = 0; index < selectors.length; index += 1) {
            var element = doc.querySelector(selectors[index]);
            if (element) {
                return element;
            }
        }
        return null;
    }

    function canvasOf(doc) {
        var win = doc.defaultView;
        var painted = [doc.body, doc.documentElement]
            .map(function (element) {
                return win.getComputedStyle(element).backgroundColor;
            })
            .filter(function (color) {
                return !TRANSPARENT.test(color);
            });
        return painted.length ? painted[0] : '#ffffff';
    }

    // ---------------------------------------------------------------- states sent by the server

    var events = subscribed(received, function (open) {
        connected = open;
        refreshed();
    });

    function received(next) {
        state = next;
        var rendering = next.rendering;
        if (rendering && rendering.update !== shownUpdate && loading === null) {
            load(rendering);
        }
        if (next.stopped) {
            stop();
            return;
        }
        refreshed();
    }

    function stop() {
        if (stopped) {
            return;
        }
        stopped = true;
        events.close();
        refreshed();
    }

    function refreshed() {
        noted();
        described();
        listed();
        placeMarkers();
    }

    // ---------------------------------------------------------------- loading and showing

    function load(rendering) {
        loading = rendering.update;
        var frame = frames[shown === 0 ? 1 : 0];
        frame.onload = function () {
            settled(frame, rendering);
        };
        frame.contentWindow.location.replace(rendering.url + window.location.hash);
    }

    function settled(frame, rendering) {
        var doc = frame.contentDocument;
        if (loading !== rendering.update || !doc || !doc.body) {
            return;
        }
        var fonts = doc.fonts && doc.fonts.ready ? doc.fonts.ready : Promise.resolve();
        fonts.then(twoFrames).then(function () {
            swapped(frame, rendering);
        });
    }

    function twoFrames() {
        return new Promise(function (resolve) {
            window.requestAnimationFrame(function () {
                window.requestAnimationFrame(resolve);
            });
        });
    }

    function swapped(frame, rendering) {
        if (loading !== rendering.update) {
            return;
        }
        var doc = frame.contentDocument;
        styled(doc);
        var before = shown >= 0 ? frames[shown] : null;
        var after = signed(doc);
        var previous = before ? signed(before.contentDocument) : null;
        if (before) {
            anchored(before, frame, previous, after);
        }
        frame.classList.add('adocent-shown');
        if (before) {
            before.classList.remove('adocent-shown');
        }
        shown = frames.indexOf(frame);
        shownUpdate = rendering.update;
        loading = null;
        document.title = doc.title || 'adocent watch';
        if (previous) {
            tinted(previous, after);
        }
        frame.contentWindow.addEventListener('resize', placeMarkers);
        frame.contentWindow.addEventListener('keydown', escaped);
        homed(doc);
        linked(frame);
        if (before) {
            before.onload = null;
            before.contentWindow.location.replace('about:blank');
        }
        refreshed();
        if (state && state.rendering && state.rendering.update !== shownUpdate) {
            load(state.rendering);
        }
    }

    function styled(doc) {
        if (doc.getElementById('adocent-frame-style')) {
            return;
        }
        var style = doc.createElement('style');
        style.id = 'adocent-frame-style';
        style.textContent = FRAME_STYLE;
        doc.head.appendChild(style);
    }

    // ---------------------------------------------------------------- telling blocks apart

    function markOf(element) {
        var match = MARK_PATTERN.exec(element.getAttribute('class') || '');
        return match ? Number(match[1]) : -1;
    }

    // The blocks holding text of their own, each with what tells it apart. A block holding nothing
    // but other blocks, such as a list around its items, is left out: its items say whether it
    // changed, and every such block would otherwise look like every other one.
    function signed(doc) {
        return Array.prototype.slice.call(doc.querySelectorAll(MARK_SELECTOR))
            .filter(function (element) {
                return markOf(element) >= 0;
            })
            .map(function (element) {
                return { element: element, text: ownText(element) };
            })
            .filter(function (entry) {
                return entry.text.length > 0;
            })
            .map(function (entry) {
                return { element: entry.element, signature: entry.element.tagName + '|' + entry.text };
            });
    }

    // The text a block holds itself, leaving out the blocks inside it and the text a rendering
    // generates. A cross-reference counts by its target rather than by its text, which carries the
    // number of whatever it points at.
    function ownText(element) {
        var text = '';
        for (var child = element.firstChild; child; child = child.nextSibling) {
            text += childText(child);
        }
        return text.replace(/\s+/g, ' ').trim();
    }

    function childText(child) {
        if (child.nodeType === Node.TEXT_NODE) {
            return child.nodeValue;
        }
        if (child.nodeType !== Node.ELEMENT_NODE || markOf(child) >= 0 || child.matches(GENERATED)) {
            return '';
        }
        var href = child.getAttribute('href') || '';
        if (child.tagName === 'A' && href.charAt(0) === '#') {
            return ' ' + href + ' ';
        }
        if (child.tagName === 'IMG') {
            return ' ' + (child.getAttribute('src') || '') + ' ';
        }
        var text = ownText(child);
        return ' ' + (HEADING.test(child.tagName) ? text.replace(LEADING_NUMBER, '') : text) + ' ';
    }

    function grouped(entries) {
        var groups = {};
        entries.forEach(function (entry) {
            (groups[entry.signature] = groups[entry.signature] || []).push(entry.element);
        });
        return groups;
    }

    // ---------------------------------------------------------------- keeping the place

    function anchored(before, after, previous, next) {
        keptTableOfContents(before.contentDocument, after.contentDocument);
        var beforeWindow = before.contentWindow;
        var afterWindow = after.contentWindow;
        if (beforeWindow.scrollY <= 0) {
            afterWindow.scrollTo(beforeWindow.scrollX, 0);
            return;
        }
        var candidates = grouped(next);
        var occurrences = grouped(previous);
        for (var index = topmost(previous); index >= 0; index -= 1) {
            var entry = previous[index];
            var matches = candidates[entry.signature];
            if (matches) {
                var occurrence = Math.max(occurrences[entry.signature].indexOf(entry.element), 0);
                var match = matches[Math.min(occurrence, matches.length - 1)];
                var offset = entry.element.getBoundingClientRect().top;
                afterWindow.scrollTo(beforeWindow.scrollX, match.getBoundingClientRect().top + afterWindow.scrollY - offset);
                return;
            }
        }
        afterWindow.scrollTo(beforeWindow.scrollX, beforeWindow.scrollY);
    }

    // The deepest block crossing the top of the screen, or the first block below it.
    function topmost(entries) {
        var chosen = -1;
        for (var index = 0; index < entries.length; index += 1) {
            var box = entries[index].element.getBoundingClientRect();
            if (box.height > 0 && box.top <= 1 && box.bottom > 1) {
                chosen = index;
            } else if (box.height > 0 && box.top > 1) {
                return chosen >= 0 ? chosen : index;
            }
        }
        return chosen;
    }

    function keptTableOfContents(beforeDoc, afterDoc) {
        var beforeToc = beforeDoc.getElementById('toc');
        var afterToc = afterDoc.getElementById('toc');
        if (beforeToc && afterToc) {
            afterToc.scrollTop = beforeToc.scrollTop;
        }
    }

    // ---------------------------------------------------------------- tinting what changed

    function tinted(previous, next) {
        var counts = {};
        previous.forEach(function (entry) {
            counts[entry.signature] = (counts[entry.signature] || 0) + 1;
        });
        next.forEach(function (entry) {
            if (counts[entry.signature] > 0) {
                counts[entry.signature] -= 1;
            } else {
                flashed(entry.element);
            }
        });
    }

    function flashed(element) {
        element.classList.remove('adocent-changed');
        void element.offsetWidth;
        element.classList.add('adocent-changed');
        element.addEventListener('animationend', function () {
            element.classList.remove('adocent-changed');
        }, { once: true });
    }

    // ---------------------------------------------------------------- pinning findings on blocks

    function markFor(finding) {
        var rendering = state && state.rendering;
        if (!rendering) {
            return -1;
        }
        if (located.update !== rendering.update) {
            located = { update: rendering.update, byPath: indexed(rendering.marks) };
        }
        var entries = located.byPath[finding.path];
        if (!entries) {
            return -1;
        }
        var low = 0;
        var high = entries.length - 1;
        var found = -1;
        while (low <= high) {
            var middle = (low + high) >> 1;
            if (entries[middle].line <= finding.line) {
                found = middle;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return found < 0 ? -1 : entries[found].index;
    }

    function indexed(marks) {
        var byPath = {};
        marks.forEach(function (mark, index) {
            (byPath[mark[0]] = byPath[mark[0]] || []).push({ line: mark[1], index: index });
        });
        Object.keys(byPath).forEach(function (path) {
            byPath[path].sort(function (first, second) {
                return first.line - second.line || first.index - second.index;
            });
        });
        return byPath;
    }

    function shownDocument() {
        return shown >= 0 ? frames[shown].contentDocument : null;
    }

    function elementFor(finding) {
        var doc = shownDocument();
        var mark = markFor(finding);
        return doc && mark >= 0 ? doc.querySelector('.adocent-mark-' + mark) : null;
    }

    function targetOf(element) {
        return SECTION.test(element.getAttribute('class') || '')
            ? element.querySelector(HEADING_CHILD) || element
            : element;
    }

    function stale() {
        return Boolean(state && state.lint && (!state.rendering || state.lint.update !== state.rendering.update));
    }

    function placeMarkers() {
        var doc = shownDocument();
        if (!doc || !doc.body) {
            return;
        }
        var existing = doc.getElementById('adocent-markers');
        if (existing) {
            existing.remove();
        }
        if (!state || !state.lint) {
            return;
        }
        var win = doc.defaultView;
        var layer = doc.createElement('div');
        layer.id = 'adocent-markers';
        layer.classList.toggle('adocent-stale', stale());
        var content = doc.getElementById('content') || doc.body;
        var column = content.getBoundingClientRect().right - parseFloat(win.getComputedStyle(content).paddingRight || '0');
        var left = Math.min(column + MARKER_GAP_PX, doc.documentElement.clientWidth - MARKER_EDGE_PX) + win.scrollX;
        pinned(doc).forEach(function (pin) {
            var marker = doc.createElement('button');
            marker.type = 'button';
            marker.className = 'adocent-marker adocent-marker-' + (pin.errors ? 'error' : 'warning');
            marker.style.left = left + 'px';
            marker.style.top = (targetOf(pin.element).getBoundingClientRect().top + win.scrollY + MARKER_DROP_PX) + 'px';
            marker.title = pin.findings.map(spoken).join('\n');
            marker.addEventListener('click', function () {
                opened(true);
            });
            layer.appendChild(marker);
        });
        doc.body.appendChild(layer);
    }

    function pinned(doc) {
        var pins = {};
        var order = [];
        state.lint.findings.forEach(function (finding) {
            var mark = markFor(finding);
            var element = mark >= 0 ? doc.querySelector('.adocent-mark-' + mark) : null;
            if (!element) {
                return;
            }
            if (!pins[mark]) {
                pins[mark] = { element: element, findings: [], errors: false };
                order.push(mark);
            }
            pins[mark].findings.push(finding);
            pins[mark].errors = pins[mark].errors || finding.severity === 'error';
        });
        return order.map(function (mark) {
            return pins[mark];
        });
    }

    function spoken(finding) {
        return finding.severity + ' ' + finding.rule + ': ' + finding.message;
    }

    // ---------------------------------------------------------------- the findings panel

    function listed() {
        list.replaceChildren();
        var lint = state && state.lint;
        panel.classList.toggle('adocent-stale', stale() || Boolean(state && state.linting));
        if (!lint) {
            list.appendChild(empty(state && state.linting ? 'Linting...' : 'No lint has finished yet.'));
            panelTitle.textContent = 'Findings';
            return;
        }
        panelTitle.textContent = counted(lint.findings, 'error') + ' errors, ' + counted(lint.findings, 'warning') + ' warnings';
        if (!lint.findings.length) {
            list.appendChild(empty('Lint found nothing.'));
            return;
        }
        lint.findings.forEach(function (finding) {
            list.appendChild(item(finding));
        });
    }

    function item(finding) {
        var entry = document.createElement('li');
        entry.className = 'adocent-finding adocent-finding-' + finding.severity;
        var dot = document.createElement('span');
        dot.className = 'adocent-finding-dot';
        var text = document.createElement('span');
        text.className = 'adocent-finding-message';
        text.textContent = finding.message;
        var where = document.createElement('span');
        where.className = 'adocent-finding-where';
        where.textContent = finding.path + ':' + finding.line + ':' + finding.column + '  ' + finding.severity + '  ' + finding.rule;
        entry.append(dot, text, where);
        if (elementFor(finding)) {
            entry.addEventListener('click', function () {
                revealed(finding);
            });
        } else {
            entry.classList.add('adocent-unplaced');
            entry.title = 'No block of the preview holds this line';
        }
        return entry;
    }

    function empty(text) {
        var entry = document.createElement('li');
        entry.className = 'adocent-empty';
        entry.textContent = text;
        return entry;
    }

    function revealed(finding) {
        var element = elementFor(finding);
        if (element) {
            targetOf(element).scrollIntoView({ block: 'center' });
            flashed(element);
        }
    }

    function counted(findings, severity) {
        return findings.filter(function (finding) {
            return finding.severity === severity;
        }).length;
    }

    function opened(open) {
        panel.hidden = !open;
        panel.parentNode.classList.toggle('adocent-open', open);
        badge.setAttribute('aria-expanded', String(open));
    }

    function escaped(event) {
        if (event.key === 'Escape' && !panel.hidden) {
            opened(false);
        }
    }

    badge.addEventListener('click', function () {
        opened(panel.hidden);
    });
    window.addEventListener('keydown', escaped);

    // ---------------------------------------------------------------- the badge and the message

    function described() {
        badge.className = 'adocent-badge';
        var parts = [];
        if (stopped) {
            badge.classList.add('adocent-stopped');
            parts.push(text('Watch stopped'));
        } else if (!state) {
            parts.push(text('Connecting...'));
        } else if (!connected) {
            parts.push(text('Reconnecting...'));
        } else {
            parts = progress();
        }
        if (state && state.rendering) {
            parts.push(text(' · Updated ' + state.rendering.at));
        }
        if (state && state.lint) {
            parts.push(text(' · '), count(state.lint.findings, 'error'), text(', '), count(state.lint.findings, 'warning'));
        }
        badge.replaceChildren.apply(badge, parts);
        badge.title = badge.textContent;
    }

    function progress() {
        var parts = [];
        if (state.updating || state.linting) {
            badge.classList.add('adocent-busy');
        }
        if (state.failure) {
            badge.classList.add('adocent-failed');
            parts.push(text('Update failed: ' + state.failure));
        } else if (state.lintFailure && !state.linting) {
            badge.classList.add('adocent-failed');
            parts.push(text('Lint failed: ' + state.lintFailure));
        } else {
            parts.push(text(state.updating ? 'Updating' : state.linting ? 'Linting' : 'Watching'));
        }
        return parts;
    }

    function count(findings, severity) {
        var amount = counted(findings, severity);
        var span = document.createElement('span');
        span.className = amount ? 'adocent-count-' + severity : '';
        span.textContent = amount + ' ' + severity + (amount === 1 ? '' : 's');
        return span;
    }

    function text(value) {
        return document.createTextNode(value);
    }

    function noted() {
        if (shown >= 0) {
            message.hidden = true;
            return;
        }
        message.hidden = false;
        var failure = state && state.failure;
        message.classList.toggle('adocent-failed', Boolean(failure));
        if (stopped) {
            message.textContent = 'Watch stopped before the first rendering.';
        } else if (failure) {
            message.textContent = 'The document did not render:\n' + failure;
        } else {
            message.textContent = 'Rendering ' + (state ? state.document : 'the document') + '...';
        }
    }

    refreshed();
})();
