// The outer page owns fragment history because renderings move between disposable frames.
// Replacing a frame's location follows native anchors without adding a second history entry.
function followedFragment() {
  const frame = document.querySelector('.adocent-shown');
  if (frame) {
    const win = frame.contentWindow;
    win.location.replace(new URL(window.location.hash || '#', win.location.href).href);
  }
}

function ordinaryClick(event) {
  const modified = event.metaKey || event.ctrlKey || event.shiftKey || event.altKey;
  return !event.defaultPrevented && event.button === 0 && !modified;
}

function ownContext(link) {
  const base = link.ownerDocument.querySelector('base[target]');
  const target = link.target || (base ? base.target : '');
  return !target || target === '_self';
}

function sameDocument(address, current) {
  const samePage = address.origin === current.origin && address.pathname === current.pathname;
  const sameQuery = !address.search || address.search === current.search;
  return samePage && sameQuery;
}

function localLink(event) {
  if (!ordinaryClick(event)) {
    return null;
  }
  const link = event.target.closest ? event.target.closest('a[href]') : null;
  if (!link || link.hasAttribute('download') || !ownContext(link)) {
    return null;
  }
  const local = sameDocument(link, link.ownerDocument.location) && link.href.includes('#');
  return local ? link : null;
}

function followed(event) {
  const address = localLink(event);
  if (!address) {
    return;
  }
  // Capture before document scripts turn this click into an iframe-only smooth-scroll action.
  event.preventDefault();
  event.stopImmediatePropagation();
  if (window.location.hash !== address.hash) {
    window.history.pushState(null, '', address.hash || '#');
  }
  followedFragment();
}

export function linked(frame) {
  const win = frame.contentWindow;
  // Keep the current fragment without scrolling a new rendering away from its preserved reading position.
  win.history.replaceState(win.history.state, '', win.location.pathname + win.location.search + window.location.hash);
  frame.contentDocument.addEventListener('click', followed, true);
  win.addEventListener('hashchange', function () {
    if (frame.classList.contains('adocent-shown') && window.location.hash !== win.location.hash) {
      window.history.replaceState(window.history.state, '', win.location.hash || '#');
    }
  });
}

window.addEventListener('hashchange', followedFragment);
