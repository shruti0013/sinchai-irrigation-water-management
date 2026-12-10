/* Session-aware fetch: any 401/403 sends the user to the sign-in page. */
(function () {
  var ctx = document.body.getAttribute('data-ctx') || '';
  function toLogin() { window.top.location.replace(ctx + '/index.jsp?expired=1'); }
  window.gisFetch = function (url, opts) {
    opts = Object.assign({ credentials: 'same-origin' }, opts || {});
    return fetch(url, opts).then(function (r) {
      if (r.status === 401 || r.status === 403) { toLogin(); throw new Error('session-expired'); }
      return r;
    });
  };
  /* Call before any protected client action (layer toggle, identify...). */
  window.gisCheckSession = function () {
    return window.gisFetch(ctx + '/session-check.jsp', { cache: 'no-store' });
  };
})();
