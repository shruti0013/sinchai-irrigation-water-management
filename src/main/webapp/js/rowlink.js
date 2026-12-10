/* Whole-row links: <tr class="row-link" data-href="...">. Clicks on real links, buttons and inputs inside the row keep working. */
(function () {
  'use strict';
  function go(row) { window.location.href = row.getAttribute('data-href'); }
  document.querySelectorAll('tr[data-href]').forEach(function (row) {
    row.addEventListener('click', function (e) {
      if (e.target.closest('a, button, input, select, textarea, label')) { return; }
      if (window.getSelection && String(window.getSelection())) { return; }   // user is selecting text
      go(row);
    });
    row.addEventListener('keydown', function (e) {
      if (e.key === 'Enter' && e.target === row) { go(row); }
    });
  });
})();
