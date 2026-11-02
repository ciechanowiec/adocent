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
// how a finding is pinned on the block holding its line, how a run of lines that differs from the
// last commit is drawn beside the blocks holding it, and how a changed block is told apart from an
// unchanged one.
(function () {
    'use strict';

    var MARK_SELECTOR = '[class*="adocent-mark-"]';
    var MARK_PATTERN = /(?:^|\s)adocent-mark-(\d+)(?:\s|$)/;
    // Text a rendering generates rather than the author writes: section and footnote numbers, and
    // the markers this page adds. A change limited to these tints nothing.
    var GENERATED = '.adnum, .adfn-num, sup.footnote, sup.footnoteref, #adocent-markers, #adocent-changes, adocent-overlay';
    var HEADING = /^H[1-6]$/;
    var LEADING_NUMBER = /^\s*(?:\d+\.)+\s*/;
    var SECTION = /(?:^|\s)sect\d(?:\s|$)/;
    var LIST = /(?:^|\s)(?:o|u|d|co|hd|q)list(?:\s|$)/;
    var HEADING_CHILD = ':scope > h1, :scope > h2, :scope > h3, :scope > h4, :scope > h5, :scope > h6';
    // The text of a list item, without the blocks attached to it, which carry marks of their own.
    var ITEM_TEXT_CHILD = ':scope > p';
    // A source line that opens the block after it rather than ending the one before it: a blank line,
    // an anchor or attribute list, a block title, a line comment, or a conditional directive opening
    // the lines it includes or excludes. Held by the block before, such a directive lands on whatever
    // precedes it, often a passthrough block that occupies no space, and its mark is lost.
    var LEADING = /^\s*$|^\[.*\]$|^\.[^\s.]|^\/\/(?!\/\/)|^if(?:n?def|eval)::/;
    // A leading line belonging to the block after it: an anchor or attribute list, a block title, or
    // a conditional directive.
    var OPENING = /^\[.*\]$|^\.[^\s.]|^if(?:n?def|eval)::/;
    // Every mark beside the text stands on one rail left of the text column: a stretch of it for
    // lines added or changed since the last commit, a short cut across it where lines were deleted,
    // and a dot on it for the findings of a block, level with the block's first line.
    var RAIL_GAP_PX = 14;
    var RAIL_EDGE_PX = 6;
    var DOT_PX = 10;
    var CUT_GAP_PX = 6;
    var RULER_MIN_PX = 3;
    // A changed line is compared word by word with the line it replaced, unless the two keep too
    // little in common to read as one edited line or are too long to compare at once.
    var WORD = /[\p{L}\p{N}_]+|\s+|[^\p{L}\p{N}_\s]/gu;
    var WORD_PAIRS_MAX = 250000;
    var WORD_KEPT_MIN = 0.4;
    var FRAME_STYLE = [
        '.adocent-changed { animation: adocent-tint 2s ease-out; }',
        '@keyframes adocent-tint {',
        '  from { background-color: rgba(255, 214, 10, 0.42); }',
        '  to { background-color: rgba(255, 214, 10, 0); }',
        '}',
        '#adocent-changes, #adocent-markers { position: absolute; top: 0; left: 0; width: 0; height: 0; }',
        // The rails lie above the text of a rendering but below the boxes that its own scripts open
        // over the text, such as the previews of cross-references and footnotes.
        '#adocent-changes { z-index: 1; }',
        '#adocent-markers { z-index: 2; }',
        '.adocent-stretch, .adocent-cut, .adocent-marker { position: absolute; margin: 0; padding: 0; border: 0;',
        '  cursor: pointer; }',
        '.adocent-stretch { width: 4px; border-radius: 2px; background: #6ea37e; }',
        '.adocent-cut { width: 12px; height: 4px; margin: -2px 0 0 -4px; border-radius: 2px; background: #be554d; }',
        '.adocent-stretch:hover, .adocent-cut:hover, .adocent-stretch.adocent-active, .adocent-cut.adocent-active {',
        '  filter: brightness(0.78); }',
        '.adocent-marker { width: 10px; height: 10px; margin-left: -3px; border-radius: 50%;',
        '  box-shadow: 0 0 0 2px var(--adocent-rail-canvas, #ffffff); transition: transform 0.12s ease; }',
        '.adocent-marker:hover, .adocent-marker.adocent-active { transform: scale(1.25); }',
        '.adocent-marker.adocent-active { box-shadow: 0 0 0 2px var(--adocent-rail-canvas, #ffffff),',
        '  0 0 0 3.5px currentColor; }',
        '.adocent-marker-error { background: #d93025; color: #d93025; }',
        '.adocent-marker-warning { background: #e8a200; color: #e8a200; }',
        '#adocent-markers.adocent-stale .adocent-marker { opacity: 0.35; }',
        '@media (prefers-reduced-motion: reduce) { .adocent-marker { transition: none; } }'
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
    var closer = byId('adocent-panel-close');
    var ruler = byId('adocent-ruler');
    var card = byId('adocent-diff');
    var cardTitle = byId('adocent-diff-title');
    var cardWhere = byId('adocent-diff-where');
    var cardLines = byId('adocent-diff-lines');
    var cardCloser = byId('adocent-diff-close');
    var overlay = overlaid();

    var shown = -1;
    var shownUpdate = null;
    var loading = null;
    var state = null;
    var stopped = false;
    var connected = false;
    var located = { update: null, byPath: {} };
    // What opened the panel or the card, named so that it outlives the marks drawn again on every state.
    var openedBy = null;
    var comparedBy = null;
    var pressedOutside = false;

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
        root.append(style, ruler, card, dock);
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
        placed();
    }

    function placed() {
        placeChanges();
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
        frame.contentWindow.addEventListener('resize', placed);
        frame.contentWindow.addEventListener('keydown', escaped);
        frame.contentWindow.addEventListener('pointerdown', pressed);
        frame.contentWindow.addEventListener('pointerup', released);
        frame.contentWindow.addEventListener('scroll', function () {
            compared(null);
        }, { passive: true });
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
        return markAt(finding.path, finding.line);
    }

    // The mark of the last block of a file starting at or before a line, which is the block holding it.
    function markAt(path, line) {
        var entries = entriesOf(path);
        var found = lastAtOrBefore(entries, line);
        return found < 0 ? -1 : entries[found].index;
    }

    function entriesOf(path) {
        var rendering = state && state.rendering;
        if (!rendering) {
            return [];
        }
        if (located.update !== rendering.update) {
            located = { update: rendering.update, byPath: indexed(rendering.marks) };
        }
        return located.byPath[path] || [];
    }

    function lastAtOrBefore(entries, line) {
        var low = 0;
        var high = entries.length - 1;
        var found = -1;
        while (low <= high) {
            var middle = (low + high) >> 1;
            if (entries[middle].line <= line) {
                found = middle;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return found;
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
        if (SECTION.test(element.getAttribute('class') || '')) {
            return element.querySelector(HEADING_CHILD) || element;
        }
        return element.tagName === 'LI' ? element.querySelector(ITEM_TEXT_CHILD) || element : element;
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
        var layer = railLayer(doc, 'adocent-markers');
        layer.classList.toggle('adocent-stale', stale());
        var left = railLeft(doc);
        var present = false;
        pinned(doc).forEach(function (pin) {
            var marker = doc.createElement('button');
            marker.type = 'button';
            marker.className = 'adocent-marker adocent-marker-' + (pin.errors ? 'error' : 'warning');
            marker.classList.toggle('adocent-active', !panel.hidden && openedBy === pin.mark);
            present = present || marker.classList.contains('adocent-active');
            marker.style.left = left + 'px';
            marker.style.top = (firstLineMiddle(targetOf(pin.element)) + win.scrollY - DOT_PX / 2) + 'px';
            marker.title = pin.findings.map(spoken).join('\n');
            marker.addEventListener('click', function () {
                opened(panel.hidden || openedBy !== pin.mark, pin.mark);
            });
            layer.appendChild(marker);
        });
        if (!present) {
            openedBy = null;
        }
        doc.body.appendChild(layer);
    }

    // A layer of the rendering holding marks, named so a rendering scrolled or resized has it drawn
    // again, and carrying the canvas of the rendering for the rim that sets a dot off the rail.
    function railLayer(doc, id) {
        var layer = doc.createElement('div');
        layer.id = id;
        layer.style.setProperty('--adocent-rail-canvas', canvasOf(doc));
        return layer;
    }

    function railLeft(doc) {
        var win = doc.defaultView;
        var content = doc.getElementById('content') || doc.body;
        var column = content.getBoundingClientRect().left + parseFloat(win.getComputedStyle(content).paddingLeft || '0');
        return Math.max(column - RAIL_GAP_PX, RAIL_EDGE_PX) + win.scrollX;
    }

    // The middle of the first line of text a block shows, measured where the text is set, since
    // the padding and line height of a block say little about where its first line sits.
    function firstLineMiddle(element) {
        var walker = element.ownerDocument.createTreeWalker(element, NodeFilter.SHOW_TEXT, {
            acceptNode: function (node) {
                return /\S/.test(node.nodeValue) ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_SKIP;
            }
        });
        var node = walker.nextNode();
        if (node) {
            var range = element.ownerDocument.createRange();
            range.selectNodeContents(node);
            var boxes = range.getClientRects();
            if (boxes.length) {
                return (boxes[0].top + boxes[0].bottom) / 2;
            }
        }
        var box = element.getBoundingClientRect();
        return box.top + Math.min(box.height / 2, DOT_PX);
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
                pins[mark] = { mark: mark, element: element, findings: [], errors: false };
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

    // ---------------------------------------------------------------- what differs from the last commit

    // Each run of lines that differs from the last commit is drawn beside the blocks holding it: a
    // stretch of the rail for lines added or changed, and a cut across it in the gap where lines were
    // deleted. Runs drawn over the same stretch or at the same gap become one mark. The ruler by the
    // scrollbar shows every mark over the height of the whole document.
    function placeChanges() {
        var doc = shownDocument();
        var existing = doc && doc.getElementById('adocent-changes');
        if (existing) {
            existing.remove();
        }
        ruler.replaceChildren();
        var drawn = doc && doc.body && state && state.rendering ? drawnChanges(doc) : [];
        ruler.hidden = drawn.length === 0;
        if (!drawn.length) {
            compared(null);
            return;
        }
        var win = doc.defaultView;
        var layer = railLayer(doc, 'adocent-changes');
        var left = railLeft(doc);
        var height = Math.max(doc.documentElement.scrollHeight, 1);
        var present = false;
        drawn.forEach(function (mark) {
            var element = doc.createElement('button');
            element.type = 'button';
            element.className = mark.deleted ? 'adocent-cut' : 'adocent-stretch';
            element.style.left = left + 'px';
            element.style.top = (mark.top + win.scrollY) + 'px';
            if (!mark.deleted) {
                element.style.height = (mark.bottom - mark.top) + 'px';
            }
            element.title = mark.deleted ? 'Show what was deleted since the last commit'
                : 'Show what changed since the last commit';
            var key = mark.key + '|' + state.rendering.update;
            if (comparedBy === key) {
                element.classList.add('adocent-active');
                present = true;
            }
            element.addEventListener('click', function () {
                if (comparedBy === key) {
                    compared(null);
                } else {
                    compared(mark, element, key);
                }
            });
            layer.appendChild(element);
            ruler.appendChild(tick(mark, win, height));
        });
        doc.body.appendChild(layer);
        if (!present) {
            compared(null);
        }
    }

    function tick(mark, win, height) {
        var viewport = win.innerHeight;
        // Keep document coordinates from the measurement, before another click changes the scroll position.
        var top = mark.top + win.scrollY;
        var middle = top + (mark.deleted ? 0 : mark.bottom - mark.top) / 2;
        var element = document.createElement('button');
        element.type = 'button';
        element.className = 'adocent-tick adocent-tick-' + (mark.deleted ? 'deleted' : 'changed');
        element.style.top = (top / height * viewport) + 'px';
        if (!mark.deleted) {
            element.style.height = Math.max((mark.bottom - mark.top) / height * viewport, RULER_MIN_PX) + 'px';
        }
        element.title = mark.deleted ? 'Deleted since the last commit' : 'Changed since the last commit';
        element.addEventListener('click', function () {
            win.scrollTo(win.scrollX, middle - viewport / 2);
        });
        return element;
    }

    // The marks to draw, in the order they stand in the rendering, each with the runs it shows.
    // Their positions are measured on the screen, against the top of the viewport.
    function drawnChanges(doc) {
        var stretches = [];
        var cuts = [];
        (state.rendering.changes || []).forEach(function (change) {
            if (change.count > 0) {
                var span = spanOf(doc, change);
                if (span) {
                    stretches.push({ top: span.top, bottom: span.bottom, changes: [change] });
                }
            } else {
                var gap = gapOf(doc, change);
                if (gap !== null) {
                    cuts.push({ top: gap, deleted: true, changes: [change] });
                }
            }
        });
        return joined(stretches, function (last, next) {
            return next.top <= last.bottom;
        }).concat(joined(cuts, function (last, next) {
            return next.top - last.top < DOT_PX;
        })).sort(function (first, second) {
            return first.top - second.top;
        }).map(function (mark) {
            mark.key = mark.changes.map(function (change) {
                return change.path + ':' + change.line + ':' + change.count;
            }).join(' ');
            return mark;
        });
    }

    function joined(marks, touching) {
        marks.sort(function (first, second) {
            return first.top - second.top;
        });
        return marks.reduce(function (kept, next) {
            var last = kept[kept.length - 1];
            if (last && touching(last, next)) {
                last.bottom = Math.max(last.bottom, next.bottom);
                last.changes = last.changes.concat(next.changes);
            } else {
                kept.push(next);
            }
            return kept;
        }, []);
    }

    // The screen span of the blocks holding a run: the block holding its first line of content and
    // every block starting within it, each measured by the part a reader takes for it, such as a
    // section heading or the first item of a list.
    function spanOf(doc, change) {
        var last = change.line + change.count - 1;
        var entries = entriesOf(change.path);
        var marks = entries.filter(function (entry) {
            return entry.line > change.line && entry.line <= last;
        }).map(function (entry) {
            return entry.index;
        });
        marks.push(holderOf(change));
        var boxes = marks.map(function (mark) {
            var element = mark >= 0 ? doc.querySelector('.adocent-mark-' + mark) : null;
            return element ? spannedPart(element).getBoundingClientRect() : null;
        }).filter(function (box) {
            return box && box.height > 0;
        });
        if (!boxes.length) {
            return null;
        }
        return {
            top: Math.min.apply(null, boxes.map(function (box) {
                return box.top;
            })),
            bottom: Math.max.apply(null, boxes.map(function (box) {
                return box.bottom;
            }))
        };
    }

    // A list starts on the line of its first item and holds every item after it, each carrying a
    // mark of its own. Measured whole, it would draw a change to its first item down the length of
    // the items left as they were, so it stands for its first item instead.
    function spannedPart(element) {
        if (LIST.test(element.getAttribute('class') || '')) {
            var item = element.querySelector(MARK_SELECTOR);
            return item ? targetOf(item) : element;
        }
        return targetOf(element);
    }

    // The mark of the block holding a run. Blank lines, anchors, attribute lists, block titles, and
    // comments open the block after them, so a run starting with them leaves the block before it
    // untouched, and is held by the block of its first line of content. A run of nothing else is held
    // by the next block when it names an anchor, attributes, or a title, since those belong to that
    // block even across lines left as they were, and otherwise by the block its first line falls in.
    function holderOf(change) {
        var lead = 0;
        while (lead < change.now.length && LEADING.test(change.now[lead])) {
            lead++;
        }
        if (lead < change.count) {
            return markAt(change.path, change.line + lead);
        }
        var entries = entriesOf(change.path);
        var following = entries[lastAtOrBefore(entries, change.line + change.count - 1) + 1];
        return following && change.now.some(function (line) {
            return OPENING.test(line);
        }) ? following.index : markAt(change.path, change.line);
    }

    // Where deleted lines stood: in the gap above the first block starting after them, or below the
    // block they ended, when nothing of their file follows them.
    function gapOf(doc, change) {
        var entries = entriesOf(change.path);
        var following = entries[lastAtOrBefore(entries, change.line) + 1];
        var next = following ? doc.querySelector('.adocent-mark-' + following.index) : null;
        if (next && targetOf(next).getBoundingClientRect().height > 0) {
            var top = targetOf(next).getBoundingClientRect().top;
            var above = next.previousElementSibling;
            var bottom = above ? above.getBoundingClientRect().bottom : top - 2 * CUT_GAP_PX;
            return bottom < top ? (bottom + top) / 2 : top - CUT_GAP_PX;
        }
        var mark = markAt(change.path, change.line);
        var ended = mark >= 0 ? doc.querySelector('.adocent-mark-' + mark) : null;
        return ended && ended.getBoundingClientRect().height > 0 ? ended.getBoundingClientRect().bottom + CUT_GAP_PX : null;
    }

    // Opens the card showing what a mark's runs were and are, beside the mark, or closes it.
    function compared(mark, element, key) {
        var doc = shownDocument();
        var active = doc && doc.querySelector('#adocent-changes .adocent-active');
        if (active) {
            active.classList.remove('adocent-active');
        }
        comparedBy = mark ? key : null;
        if (!mark) {
            card.hidden = true;
            return;
        }
        element.classList.add('adocent-active');
        cardTitle.textContent = mark.deleted ? 'Deleted' : mark.changes.every(function (change) {
            return change.removed === 0;
        }) ? 'Added' : 'Changed';
        cardWhere.textContent = where(mark.changes) + ' · since the last commit';
        cardLines.replaceChildren();
        mark.changes.forEach(function (change, index) {
            if (index > 0) {
                cardLines.appendChild(diffLine('', 'adocent-diff-gap', '\u22ef'));
            }
            // The lines of a run pair up in order, each line as it was with the line now in its place.
            var paired = change.was.map(function (line, at) {
                return at < change.now.length ? worded(line, change.now[at]) : null;
            });
            change.was.forEach(function (line, at) {
                cardLines.appendChild(diffLine(line, 'adocent-diff-was', '\u2212', paired[at] && paired[at].was));
            });
            omitted(change.removed - change.was.length);
            change.now.forEach(function (line, at) {
                cardLines.appendChild(diffLine(line, 'adocent-diff-now', '+', paired[at] && paired[at].now));
            });
            omitted(change.count - change.now.length);
        });
        card.hidden = false;
        var box = element.getBoundingClientRect();
        var win = doc.defaultView;
        card.style.left = Math.min(box.right + 12, win.innerWidth - card.offsetWidth - 16) + 'px';
        card.style.top = Math.max(Math.min(box.top, win.innerHeight - card.offsetHeight - 12), 12) + 'px';
    }

    // Lines of the document go by their numbers, and lines of an included file by its path as well.
    function where(changes) {
        var marks = state.rendering.marks;
        var main = marks.length ? marks[0][0] : null;
        var named = changes.some(function (change) {
            return change.path !== main;
        });
        return changes.map(function (change) {
            var lines = change.count === 0 ? 'after line ' + change.line
                : change.count === 1 ? 'line ' + change.line
                    : 'lines ' + change.line + '\u2013' + (change.line + change.count - 1);
            return named ? change.path + ', ' + lines : lines;
        }).join('; ');
    }

    function omitted(amount) {
        if (amount > 0) {
            cardLines.appendChild(diffLine(amount + ' more line' + (amount === 1 ? '' : 's'), 'adocent-diff-more', ''));
        }
    }

    // The parts of a line, when given, mark the words that differ from its paired line. They stay in
    // one element, so the line keeps a single cell beside its sign.
    function diffLine(text, kind, sign, parts) {
        var line = document.createElement('div');
        line.className = 'adocent-diff-line ' + kind;
        line.setAttribute('data-sign', sign);
        if (!parts) {
            line.textContent = text;
            return line;
        }
        var body = document.createElement('span');
        parts.forEach(function (part) {
            if (part.changed) {
                var word = document.createElement('span');
                word.className = 'adocent-diff-word';
                word.textContent = part.text;
                body.appendChild(word);
            } else {
                body.appendChild(document.createTextNode(part.text));
            }
        });
        line.appendChild(body);
        return line;
    }

    // A line as it was and the line now in its place, each split into parts kept by both and parts
    // differing, along the longest run of words they share. Null when they share too little.
    function worded(before, after) {
        var was = before.match(WORD) || [];
        var now = after.match(WORD) || [];
        if (!was.length || !now.length || was.length * now.length > WORD_PAIRS_MAX) {
            return null;
        }
        // shared[i * width + j] is the number of words shared by the words from i of was and j of now.
        var width = now.length + 1;
        var shared = new Uint32Array((was.length + 1) * width);
        for (var i = was.length - 1; i >= 0; i--) {
            for (var j = now.length - 1; j >= 0; j--) {
                shared[i * width + j] = was[i] === now[j] ? shared[(i + 1) * width + j + 1] + 1
                    : Math.max(shared[(i + 1) * width + j], shared[i * width + j + 1]);
            }
        }
        var parts = { was: [], now: [] };
        var kept = 0;
        i = 0;
        j = 0;
        while (i < was.length || j < now.length) {
            if (i < was.length && j < now.length && was[i] === now[j]) {
                kept += was[i].length;
                joinedPart(parts.was, was[i], false);
                joinedPart(parts.now, now[j], false);
                i++;
                j++;
            } else if (i < was.length && (j === now.length || shared[(i + 1) * width + j] >= shared[i * width + j + 1])) {
                joinedPart(parts.was, was[i], true);
                i++;
            } else {
                joinedPart(parts.now, now[j], true);
                j++;
            }
        }
        if (kept < WORD_KEPT_MIN * Math.max(before.length, after.length)) {
            return null;
        }
        return { was: bridged(parts.was), now: bridged(parts.now) };
    }

    function joinedPart(parts, text, changed) {
        var last = parts[parts.length - 1];
        if (last && last.changed === changed) {
            last.text += text;
        } else {
            parts.push({ text: text, changed: changed });
        }
    }

    // Spacing kept between two differing parts joins them, so one edit reads as one mark.
    function bridged(parts) {
        return parts.reduce(function (kept, part, index) {
            var last = kept[kept.length - 1];
            var next = parts[index + 1];
            var spacing = !part.changed && /^\s+$/.test(part.text);
            if (last && last.changed && (part.changed || (spacing && next && next.changed))) {
                last.text += part.text;
            } else {
                kept.push({ text: part.text, changed: part.changed });
            }
            return kept;
        }, []);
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

    // Opens or closes the panel. A dot that opens it is remembered, so the same dot closes it again.
    function opened(open, by) {
        openedBy = open && by !== undefined ? by : null;
        panel.hidden = !open;
        panel.parentNode.classList.toggle('adocent-open', open);
        badge.setAttribute('aria-expanded', String(open));
        placeMarkers();
    }

    function escaped(event) {
        if (event.key !== 'Escape') {
            return;
        }
        compared(null);
        if (!panel.hidden) {
            opened(false);
        }
    }

    // A click outside the panel or the card closes it, but only a press and a release that both
    // land outside: a selection dragged out of the panel isn't a click away from it. A mark beside
    // the text toggles what it opened by its own click, so it never counts as outside.
    function pressed(event) {
        pressedOutside = outside(event);
    }

    function released(event) {
        if (pressedOutside && outside(event)) {
            compared(null);
            if (!panel.hidden) {
                opened(false);
            }
        }
        pressedOutside = false;
    }

    function outside(event) {
        return !event.composedPath().some(function (node) {
            return node === panel.parentNode || node === card
                || (node.classList && (node.classList.contains('adocent-marker')
                    || node.classList.contains('adocent-stretch') || node.classList.contains('adocent-cut')));
        });
    }

    badge.addEventListener('click', function () {
        opened(panel.hidden);
    });
    closer.addEventListener('click', function () {
        opened(false);
    });
    cardCloser.addEventListener('click', function () {
        compared(null);
    });
    window.addEventListener('keydown', escaped);
    window.addEventListener('pointerdown', pressed);
    window.addEventListener('pointerup', released);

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
