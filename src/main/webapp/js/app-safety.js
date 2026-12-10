/*
 * Shared safety net for every page (loaded from head-theme.jspf).
 *  1. Double-click protection: a POST form can only be sent once; its button shows a busy label.
 *  2. Session expiry: when a session has ended, the top-level page goes straight to sign-in.
 *  3. data-confirm-global="message": asks before an important / irreversible action.
 *  4. Required reason: <textarea data-required-when="decision=REJECTED"> must be filled when that field has that value.
 * Nothing here replaces the server-side checks; it only makes mistakes visible earlier.
 */
(function () {
  'use strict';

  var ctx = (document.body && document.body.getAttribute('data-ctx')) || '';
  if (!ctx) {
    var m = location.pathname.match(/^\/[^\/]+/);
    ctx = m && m[0] !== '/index.jsp' ? m[0] : '';
  }

  /* ---------- 2. session ---------- */
  var expired = false;
  function checkSession() {
    if (expired || document.hidden) { return; }
    if (!document.querySelector('[data-ctx]') && !document.querySelector('form[method="post" i]')) { return; }
    fetch(ctx + '/session-check.jsp', { cache: 'no-store', credentials: 'same-origin' })
      .then(function (r) {
        if (r.status === 401) {
          expired = true;
          var signInUrl = ctx + '/index.jsp?expired=1';
          if (window.top && window.top !== window.self) {
            window.top.location.replace(signInUrl);
          } else {
            window.location.replace(signInUrl);
          }
        }
      })
      .catch(function () { /* Session check is best-effort; form submission remains available. */ });
  }
  /* only portal pages (not the public landing / login page) need the check */
  if (!/\/(index\.jsp|login\.jsp)?$/.test(location.pathname) || /\/(wrd|wua|admin)\//.test(location.pathname)) {
    setInterval(checkSession, 120000);
    document.addEventListener('visibilitychange', function () { if (!document.hidden) { checkSession(); } });
  }

  /* ---------- 1, 3, 4. forms ---------- */
  function reset(form) {
    form.removeAttribute('data-sent');
    form.querySelectorAll('[data-orig-label]').forEach(function (b) {
      if (b.tagName === 'INPUT') { b.value = b.getAttribute('data-orig-label'); } else { b.textContent = b.getAttribute('data-orig-label'); }
      b.disabled = false;
      b.removeAttribute('data-orig-label');
    });
  }

  document.addEventListener('submit', function (e) {
    var form = e.target;
    if (!form || form.tagName !== 'FORM' || (form.method || '').toLowerCase() !== 'post') { return; }

    // a reason must be given for some decisions (for example a rejection)
    var req = form.querySelector('[data-required-when]');
    if (req) {
      var parts = req.getAttribute('data-required-when').split('=');
      var driver = form.elements[parts[0]];
      if (driver && driver.value === parts[1] && req.value.trim().length < 5) {
        e.preventDefault();
        alert('Please enter the reason (at least 5 characters). The WUA will see it.');
        req.focus();
        return;
      }
    }

    var msg = form.getAttribute('data-confirm-global');
    if (msg && !window.confirm(msg)) { e.preventDefault(); return; }

    if (form.getAttribute('data-sent') === '1') {           // second click while the first is still travelling
      e.preventDefault();
      return;
    }
    // Other scripts may still cancel the submit; give them a moment, then lock the form only if it was really sent.
    setTimeout(function () {
      if (e.defaultPrevented) { return; }
      form.setAttribute('data-sent', '1');
      var busy = form.getAttribute('data-busy-text') || 'Please wait...';
      form.querySelectorAll('button[type="submit"], button:not([type]), input[type="submit"]').forEach(function (b) {
        b.setAttribute('data-orig-label', b.tagName === 'INPUT' ? b.value : b.textContent);
        if (b.tagName === 'INPUT') { b.value = busy; } else { b.textContent = busy; }
        b.disabled = true;
      });
      setTimeout(function () { reset(form); }, 20000);      // server never answered: let the user try again
    }, 0);
  }, true);

  /* Back button / bfcache: a page restored from history must not stay locked. */
  window.addEventListener('pageshow', function (ev) {
    if (ev.persisted) { document.querySelectorAll('form[data-sent]').forEach(reset); }
  });
})();
