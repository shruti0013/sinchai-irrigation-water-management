/* Real theme system: swaps CSS variable sets via <html data-theme>, persists in localStorage. */
(function () {
  var KEY = 'gis-theme', root = document.documentElement;
  function current() { return root.getAttribute('data-theme') === 'light' ? 'light' : 'dark'; }
  function apply(t) {
    root.setAttribute('data-theme', t);
    try { localStorage.setItem(KEY, t); } catch (e) {}
    document.querySelectorAll('[data-theme-toggle]').forEach(function (b) {
      b.setAttribute('aria-pressed', String(t === 'light'));
    });
    window.dispatchEvent(new CustomEvent('gis-theme-change', { detail: t }));
  }
  document.addEventListener('click', function (e) {
    if (e.target.closest('[data-theme-toggle]')) apply(current() === 'dark' ? 'light' : 'dark');
  });
  // keep other open tabs in sync
  window.addEventListener('storage', function (e) {
    if (e.key === KEY && e.newValue) { root.setAttribute('data-theme', e.newValue); window.dispatchEvent(new CustomEvent('gis-theme-change', { detail: e.newValue })); }
  });
  document.querySelectorAll('[data-theme-toggle]').forEach(function (b) { b.setAttribute('aria-pressed', String(current() === 'light')); });
  window.GISTheme = { get: current, set: apply };
})();