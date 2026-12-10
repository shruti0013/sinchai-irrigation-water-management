/* Release schedule calendar. Reads the cycles embedded in the page (they come from the release cycle tables). */
(function () {
  'use strict';

  var cycles = [];
  try { cycles = JSON.parse(document.getElementById('calData').textContent || '[]'); } catch (e) { cycles = []; }

  var MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
  var DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
  var STATUS = { DRAFT: 'Draft', SCHEDULE_GENERATED: 'Schedule generated', CONFIRMED: 'Confirmed', CLOSED: 'Closed', CANCELLED: 'Cancelled' };
  var ctx = document.body.getAttribute('data-ctx') || '';

  var grid = document.getElementById('calGrid');
  var title = document.getElementById('calTitle');
  var detail = document.getElementById('calDetail');

  function pad(n) { return (n < 10 ? '0' : '') + n; }
  function iso(y, m, d) { return y + '-' + pad(m + 1) + '-' + pad(d); }      // m = 0..11, plain strings compare correctly
  function f3(v) { return Number(v || 0).toFixed(3); }
  function esc(s) { return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]; }); }
  function nice(s) { var p = s.split('-'); return +p[2] + ' ' + MONTHS[+p[1] - 1].slice(0, 3) + ' ' + p[0]; }

  var dateParts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata', year: 'numeric', month: 'numeric', day: 'numeric'
  }).formatToParts(new Date());
  var india = Object.fromEntries(dateParts.map(part => [part.type, +part.value]));
  var today = new Date(india.year, india.month - 1, india.day);
  var season = document.getElementById('calSeason');
  var wua = document.getElementById('calWua');
  var selectedId;
  [...new Set(['Kharif','Rabi','Summer', ...cycles.map(c => c.season)])].sort().forEach(name => { if (![...season.options].some(o => o.value === name)) season.add(new Option(name, name)); });
  var names = new Map(cycles.flatMap(c => c.wuas.filter(w => w.selected).map(w => [w.code, w.name])));
  [...names].sort().forEach(([code, name]) => { if (![...wua.options].some(o => o.value === code)) wua.add(new Option(name + ' (' + code + ')', code)); });
  for (const filter of [season, wua]) filter.addEventListener('change', function () {
    detail.hidden = true;
    selectedId = null;
    render();
  });
  var view = { y: today.getFullYear(), m: today.getMonth() };

  // open on the month of the nearest cycle when there is nothing in the current month
  (function () {
    if (!cycles.length) { return; }
    var cur = iso(view.y, view.m, 1), curEnd = iso(view.y, view.m, 31);
    var inMonth = cycles.some(function (c) { return c.start <= curEnd && c.end >= cur; });
    if (!inMonth) {
      var last = cycles.slice().sort(function (a, b) { return a.start < b.start ? 1 : -1; })[0];
      var p = last.start.split('-');
      view = { y: +p[0], m: +p[1] - 1 };
    }
  })();

  function render() {
    title.textContent = MONTHS[view.m] + ' ' + view.y;
    grid.innerHTML = '';

    DAYS.forEach(function (d) {
      var h = document.createElement('div'); h.className = 'cal-dow'; h.textContent = d; grid.appendChild(h);
    });

    var first = new Date(Date.UTC(view.y, view.m, 1));
    var offset = (first.getUTCDay() + 6) % 7;
    var daysIn = new Date(Date.UTC(view.y, view.m + 1, 0)).getUTCDate();
    var todayIso = iso(today.getFullYear(), today.getMonth(), today.getDate());
    var shown = cycles.filter(c => (!season.value || c.season === season.value) &&
      (!wua.value || c.wuas.some(w => w.selected && w.code === wua.value)));
    var intersects = false;

    for (var weekStart = 1 - offset; weekStart <= daysIn; weekStart += 7) {
      const week = document.createElement('div');
      week.className = 'wrd-cal-week';
      const dates = Array.from({length: 7}, (_, i) => new Date(Date.UTC(view.y, view.m, weekStart + i)));
      const keys = dates.map(date => date.toISOString().slice(0,10));
      dates.forEach((date, i) => {
        const cell = document.createElement('div');
        cell.className = 'cal-num' + (date.getUTCMonth() !== view.m ? ' outside' : '') +
          (keys[i] === todayIso ? ' current' : '');
        cell.textContent = date.getUTCDate();
        cell.style.gridColumn = i + 1;
        cell.style.gridRow = 1;
        week.append(cell);
      });
      const lanes = [];
      shown.forEach(c => {
        if (c.start > keys[6] || c.end < keys[0]) return;
        intersects = true;
        const left = keys.findIndex(key => key >= c.start);
        const right = keys.filter(key => key <= c.end).length;
        let lane = lanes.findIndex(segments => segments.every(([a,b]) => b <= left || a >= right));
        if (lane < 0) { lane = lanes.length; lanes.push([]); }
        lanes[lane].push([left, right]);
        const chip = document.createElement('button');
        chip.type = 'button';
        chip.className = 'cal-chip st-' + c.status.toLowerCase();
        chip.dataset.cycle = c.id;
        chip.style.gridColumn = (left + 1) + ' / ' + (right + 1);
        chip.style.gridRow = lane + 2;
        chip.textContent = c.season + ' ' + c.year + ' \u00b7 Cycle ' + c.no;
        chip.title = chip.textContent + ' | ' + nice(c.start) + ' to ' + nice(c.end);
        chip.setAttribute('aria-pressed', String(c.id === selectedId));
        chip.addEventListener('click', () => show(c));
        week.append(chip);
      });
      grid.append(week);
    }
    const empty = document.getElementById('calEmpty');
    empty.textContent = cycles.length ? 'No matching release cycles in this month.' : 'No release cycles have been created yet.';
    empty.hidden = intersects;
  }

  function show(c) {
    selectedId = c.id;
    grid.querySelectorAll('[data-cycle]').forEach(chip => chip.setAttribute('aria-pressed', String(chip.dataset.cycle === String(c.id))));
    var sched = 0, act = 0, anyAct = false, rows = '';
    c.wuas.forEach(function (w) {
      if (!w.selected || (wua.value && w.code !== wua.value)) { return; }                                      // only WUAs that take part in this cycle
      sched += w.scheduled;
      if (w.actual != null) { act += w.actual; anyAct = true; }
      rows += '<tr><td><strong>' + esc(w.name) + '</strong> <span class="code">(' + esc(w.code) + ')</span></td>'
            + '<td class="num">' + f3(w.scheduled) + '</td>'
            + '<td class="num">' + (w.actual == null ? '&mdash;' : f3(w.actual)) + '</td></tr>';
    });
    if (!rows) { rows = '<tr><td colspan="3" class="ent-empty">No WUA is selected for this cycle.</td></tr>'; }

    document.getElementById('calDTitle').textContent = c.season + ' ' + c.year + ' · Cycle ' + c.no;
    document.getElementById('calDMeta').textContent = nice(c.start) + ' to ' + nice(c.end) + (c.remarks ? ' · ' + c.remarks : '');
    document.getElementById('cdAvail').textContent = f3(c.available);
    document.getElementById('cdSched').textContent = f3(sched);
    document.getElementById('cdAct').innerHTML = anyAct ? f3(act) : '&mdash;';
    document.getElementById('cdActU').textContent = anyAct ? 'MCM' : '';
    document.getElementById('cdStatus').textContent = STATUS[c.status] || c.status;
    document.getElementById('calDRows').innerHTML = rows;
    document.getElementById('calDOpen').setAttribute('href', ctx + '/wrd/release-cycle?id=' + c.id);
    detail.hidden = false;
    if (window.matchMedia('(max-width:800px)').matches) detail.scrollIntoView({ block: 'nearest' });
  }

  function move(delta) {
    view.m += delta;
    if (view.m < 0) { view.m = 11; view.y--; }
    if (view.m > 11) { view.m = 0; view.y++; }
    render();
  }
  document.getElementById('calPrev').addEventListener('click', function () { move(-1); });
  document.getElementById('calNext').addEventListener('click', function () { move(1); });
  document.getElementById('calToday').addEventListener('click', function () {
    view = { y: today.getFullYear(), m: today.getMonth() }; render();
  });

  render();
})();
