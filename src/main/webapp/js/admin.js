/* Admin console: table filter, create-form helpers, reset dialog, copy button. */
(function () {
  'use strict';

  // ---- live filter: <div class="ent-toolbar" data-filter="#tableId"> with .js-q (text) and .js-cat (select)
  document.querySelectorAll('[data-filter]').forEach(function (bar) {
    var table = document.querySelector(bar.getAttribute('data-filter'));
    if (!table) { return; }
    var q = bar.querySelector('.js-q');
    var cat = bar.querySelector('.js-cat');
    var year = bar.querySelector('.js-year');
    var count = document.querySelector('[data-count-for="' + bar.getAttribute('data-filter') + '"]');
    var rows = Array.prototype.slice.call(table.querySelectorAll('tbody tr[data-search]'));

    function apply() {
      var text = q ? q.value.trim().toLowerCase() : '';
      var c = cat ? cat.value : '';
        var y = year ? year.value : '';
      var shown = 0;
      rows.forEach(function (tr) {
        var ok = (!text || tr.getAttribute('data-search').indexOf(text) !== -1) &&
                 (!c || tr.getAttribute('data-cat') === c) &&
                 (!y || tr.getAttribute('data-year') === y);
        tr.style.display = ok ? '' : 'none';
        if (ok) { shown++; }
      });
      if (count) { count.textContent = shown + ' of ' + rows.length + ' shown'; }
    }
    if (q) { q.addEventListener('input', apply); }
    if (cat) { cat.addEventListener('change', apply); }
    if (year) { year.addEventListener('change', apply); }
    apply();
  });

  // ---- create-account form
  var role = document.getElementById('role');
  var picker = document.getElementById('wuaPicker');
  var wua = document.getElementById('wuaCode');
  var user = document.getElementById('username');
  var autoName = true;

  function syncRole() {
    if (!role || !picker) { return; }
    var isWua = role.value === 'wua';
    picker.hidden = !isWua;
    if (wua) { wua.required = isWua; if (!isWua) { wua.value = ''; } }
  }
  if (role) { role.addEventListener('change', syncRole); syncRole(); }

  if (user) { user.addEventListener('input', function () { autoName = false; }); }
  if (wua && user) {
    wua.addEventListener('change', function () {
      if (!autoName && user.value) { return; }
      var code = wua.value;
      if (!code) { return; }
      var digits = code.replace(/\D/g, '');
      user.value = 'wua' + (digits || code.toLowerCase());
      autoName = true;
    });
  }

  // ---- reset-password dialog
  var dlg = document.getElementById('resetDlg');
  if (dlg) {
    document.querySelectorAll('[data-reset]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var name = btn.getAttribute('data-reset');
        document.getElementById('resetUser').value = name;
        document.getElementById('resetName').textContent = name;
        dlg.querySelector('input[name="password"]').value = '';
        if (dlg.showModal) { dlg.showModal(); } else { dlg.setAttribute('open', ''); }
      });
    });
    dlg.querySelectorAll('[data-close]').forEach(function (b) {
      b.addEventListener('click', function () { dlg.close(); });
    });
  }

  // ---- confirm before delete / disable
  document.querySelectorAll('form[data-confirm]').forEach(function (f) {
    f.addEventListener('submit', function (e) {
      if (!window.confirm(f.getAttribute('data-confirm'))) { e.preventDefault(); }
    });
  });

  // ---- copy credentials
  var copy = document.getElementById('copyCreds');
  if (copy) {
    copy.addEventListener('click', function () {
      var text = copy.getAttribute('data-text');
      function done() { copy.textContent = 'Copied'; setTimeout(function () { copy.textContent = 'Copy'; }, 1600); }
      if (navigator.clipboard) { navigator.clipboard.writeText(text).then(done); }
    });
  }
})();
