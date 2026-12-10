/* Dashboard water-storage panel (WRD, WUA and admin: read only).
 * Reads /dam-status (stored dam observations only) and redraws every minute.
 *   Latest : the newest 20 stored readings
 *   Hourly : last reading of every hour of the chosen date
 *   Daily  : last reading of every day of the chosen month
 *   Monthly: last reading of every month of the chosen year
 *   Yearly : last reading of every year
 * The tiles always show the newest stored reading, whatever period the graph shows.
 */
(function () {
  'use strict';

  var root = document.getElementById('damWidget');
  if (!root) { return; }

  var url = root.getAttribute('data-url');
  var NS = 'http://www.w3.org/2000/svg';
  var W = 860, H = 260, L = 48, R = 18, T = 12, B = 34;
  var MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

  var selPeriod = document.getElementById('dwPeriod');
  var inpDate = document.getElementById('dwDate');
  var btnApply = document.getElementById('dwApply');
  var state = { period: 'latest', date: '' };

  function el(name, attrs, parent) {
    var n = document.createElementNS(NS, name);
    Object.keys(attrs || {}).forEach(function (k) { n.setAttribute(k, attrs[k]); });
    if (parent) { parent.appendChild(n); }
    return n;
  }
  function f(v, d) { return Number(v).toFixed(d); }
  function setText(id, text) { var n = document.getElementById(id); if (n) { n.textContent = text; } }
  function two(n) { return (n < 10 ? '0' : '') + n; }

  /* "2026-10-29 18:53:12" -> parts + a comparable number (the real observation time) */
  function parse(s) {
    var m = /^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})(?::(\d{2}))?/.exec(s);
    var o = { y: +m[1], m: +m[2], d: +m[3], h: +m[4], mi: +m[5], s: +(m[6] || 0) };
    o.t = Date.UTC(o.y, o.m - 1, o.d, o.h, o.mi, o.s);
    return o;
  }
  function dateText(o) { return two(o.d) + ' ' + MONTHS[o.m - 1] + ' ' + o.y; }
  function clock(o) { return two(o.h) + ':' + two(o.mi); }
  function fullTime(o) { return dateText(o) + ', ' + clock(o) + ':' + two(o.s); }

  function axisLabel(o, period, multiDay) {
    if (period === 'year') { return String(o.y); }
    if (period === 'month') { return MONTHS[o.m - 1] + ' ' + o.y; }
    if (period === 'day') { return two(o.d) + ' ' + MONTHS[o.m - 1]; }
    return multiDay ? two(o.d) + ' ' + MONTHS[o.m - 1] + ' ' + clock(o) : clock(o);
  }

  function describe(data) {
    var d = data.date ? parse(data.date + ' 00:00:00') : null;
    switch (data.period) {
      case 'hour':  return d ? 'Hourly readings on ' + dateText(d) : '';
      case 'day':   return d ? 'Daily readings, ' + MONTHS[d.m - 1] + ' ' + d.y : '';
      case 'month': return d ? 'Monthly readings, ' + d.y : '';
      case 'year':  return 'Yearly readings';
      default:      return 'Latest ' + data.series.length + ' readings';
    }
  }

  function render(data) {
    var body = root.querySelector('.dw-body');
    if (!data || !data.dam) { body.innerHTML = '<p class="dw-empty">No dam is configured.</p>'; return; }
    setText('dwName', data.dam.label || data.dam.name);

    if (inpDate) {
      if (data.first) { inpDate.min = data.first; }
      if (data.last) { inpDate.max = data.last; }
      if (!inpDate.value) { inpDate.value = data.date; }
    }
    if (!data.latest) {
      body.innerHTML = '<p class="dw-empty">Waiting for the first reading&hellip; it appears a few seconds after the application starts.</p>';
      return;
    }
    var s = data.latest;
    setText('dwLevel', f(s.level, 2) + ' m');
    setText('dwLive', f(s.live, 2) + ' MCM');
    setText('dwGross', f(s.gross, 2) + ' MCM');
    setText('dwPct', f(s.pct, 2) + ' %');
    setText('dwTime', s.time + (data.source ? ' \u00b7 ' + data.source : '') +
      (data.stale ? ' \u00b7 \u26a0 no new reading for ' + (data.ageMinutes >= 120 ? Math.round(data.ageMinutes / 60) + ' h' : data.ageMinutes + ' min') : ''));
    setText('dwPrev', f(s.prevLive, 2) + ' MCM (' + f(s.prevPct, 1) + ' %)');
    setText('dwRange', describe(data));
    draw(data.series, data.period);
  }

  function draw(pts, period) {
    var holder = document.getElementById('dwChart');
    holder.innerHTML = '';
    var n = pts.length;
    if (n === 0) { holder.innerHTML = '<p class="dw-empty">No readings were recorded for this period.</p>'; return; }

    var times = pts.map(function (p) { return parse(p.time); });
    var multiDay = times[0].y !== times[n - 1].y || times[0].m !== times[n - 1].m || times[0].d !== times[n - 1].d;

    var top = 0;
    pts.forEach(function (p) { top = Math.max(top, p.gross, p.live, p.prevLive); });
    top = Math.max(200, Math.ceil(top / 200) * 200);

    var inner = W - L - R, t0 = times[0].t, t1 = times[n - 1].t;
    function x(i) { return n === 1 || t1 === t0 ? L + inner / 2 : L + (times[i].t - t0) * inner / (t1 - t0); }
    function y(v) { return T + (top - v) * (H - T - B) / top; }

    var svg = el('svg', { viewBox: '0 0 ' + W + ' ' + H, role: 'img' }, holder);

    for (var g = 0; g <= 4; g++) {
      var gv = top * g / 4;
      el('line', { x1: L, x2: W - R, y1: y(gv), y2: y(gv), 'class': 'grid' }, svg);
      var t = el('text', { x: L - 8, y: y(gv) + 4, 'text-anchor': 'end', 'class': 'axis' }, svg);
      t.textContent = Math.round(gv);
    }

    /* x labels: real observation times, never overlapping, never the same text twice in a row */
    var labels = times.map(function (o) { return axisLabel(o, period, multiDay); });
    var maxLen = labels.reduce(function (m, s) { return Math.max(m, s.length); }, 0);
    var minGap = Math.max(maxLen * 6.6 + 18, inner / 20);
    var shown = [];
    for (var i = 0; i < n; i++) {
      var prev = shown.length ? shown[shown.length - 1] : null;
      if (prev && (x(i) - x(prev.i) < minGap || labels[i] === prev.text)) { continue; }
      shown.push({ i: i, text: labels[i] });
    }
    var lastShown = shown[shown.length - 1];
    if (lastShown.i !== n - 1 && labels[n - 1] !== lastShown.text) {
      if (x(n - 1) - x(lastShown.i) < minGap && shown.length > 1) { shown.pop(); }
      shown.push({ i: n - 1, text: labels[n - 1] });
    }
    shown.forEach(function (sh) {
      var anchor = 'middle';
      if (x(sh.i) - L < maxLen * 3.3) { anchor = 'start'; }
      if (W - R - x(sh.i) < maxLen * 3.3) { anchor = 'end'; }
      var tx = el('text', { x: x(sh.i), y: H - 10, 'text-anchor': anchor, 'class': 'axis' }, svg);
      tx.textContent = sh.text;
      el('line', { x1: x(sh.i), x2: x(sh.i), y1: y(0), y2: y(0) + 4, 'class': 'grid' }, svg);
    });

    // A real gap (no reading stored, e.g. the application was stopped) is shown as a break, not as a made-up line.
    var diffs = [];
    for (var gi = 1; gi < n; gi++) { diffs.push(times[gi].t - times[gi - 1].t); }
    var sorted = diffs.slice().sort(function (a, b) { return a - b; });
    var median = sorted.length ? sorted[Math.floor(sorted.length / 2)] : 0;
    var maxGap = Math.max(median * 4, 30 * 60 * 1000);
    var segs = [], cur = [0];
    for (var si = 1; si < n; si++) {
      if (times[si].t - times[si - 1].t > maxGap) { segs.push(cur); cur = []; }
      cur.push(si);
    }
    segs.push(cur);

    function line(key) {
      return segs.map(function (sg) {
        return sg.map(function (i, k) { return (k ? 'L' : 'M') + x(i).toFixed(1) + ' ' + y(pts[i][key]).toFixed(1); }).join(' ');
      }).join(' ');
    }
    function area(key) {
      return segs.map(function (sg) {
        var a = sg[0], b = sg[sg.length - 1];
        return sg.map(function (i, k) { return (k ? 'L' : 'M') + x(i).toFixed(1) + ' ' + y(pts[i][key]).toFixed(1); }).join(' ')
          + ' L' + x(b).toFixed(1) + ' ' + y(0).toFixed(1) + ' L' + x(a).toFixed(1) + ' ' + y(0).toFixed(1) + ' Z';
      }).join(' ');
    }
    if (n > 1) {
      el('path', { d: area('gross'), 'class': 'area-gross' }, svg);
      el('path', { d: line('gross'), 'class': 'line-gross' }, svg);
      el('path', { d: area('live'), 'class': 'area-live' }, svg);
      el('path', { d: line('live'), 'class': 'line-live' }, svg);
      el('path', { d: line('prevLive'), 'class': 'line-prev' }, svg);
    } else {
      el('circle', { cx: x(0), cy: y(pts[0].gross), r: 5, 'class': 'dot-gross' }, svg);
      el('circle', { cx: x(0), cy: y(pts[0].live), r: 5, 'class': 'dot-live' }, svg);
    }
    segs.forEach(function (sg) {
      if (sg.length === 1 && n > 1) {
        el('circle', { cx: x(sg[0]), cy: y(pts[sg[0]].live), r: 3, 'class': 'dot-live' }, svg);
        el('circle', { cx: x(sg[0]), cy: y(pts[sg[0]].gross), r: 3, 'class': 'dot-gross' }, svg);
      }
    });
    if (n <= 40) {
      pts.forEach(function (p, i) { el('circle', { cx: x(i), cy: y(p.prevLive), r: 3.5, 'class': 'dot-prev' }, svg); });
    }

    var cursor = el('line', { y1: T, y2: H - B, 'class': 'cursor', visibility: 'hidden' }, svg);
    var tip = document.createElement('div');
    tip.className = 'dw-tip'; tip.style.display = 'none';
    holder.appendChild(tip);
    var hit = el('rect', { x: L, y: T, width: inner, height: H - T - B, 'class': 'hit' }, svg);

    function show(evt) {
      var r = svg.getBoundingClientRect();
      var px = (evt.clientX - r.left) * W / r.width;
      var best = 0, bestD = Infinity;
      for (var k = 0; k < n; k++) {
        var dd = Math.abs(x(k) - px);
        if (dd < bestD) { bestD = dd; best = k; }
      }
      var p = pts[best];
      cursor.setAttribute('x1', x(best)); cursor.setAttribute('x2', x(best)); cursor.setAttribute('visibility', 'visible');
      tip.innerHTML = '<b>' + fullTime(times[best]) + '</b><br>' +
        'Reservoir level: ' + f(p.level, 2) + ' m<br>' +
        'Gross storage: ' + f(p.gross, 2) + ' MCM<br>' +
        'Live storage: ' + f(p.live, 2) + ' MCM (' + f(p.pct, 1) + ' %)<br>' +
        'Last year (live): ' + f(p.prevLive, 2) + ' MCM';
      tip.style.display = 'block';
      var left = x(best) * r.width / W + 12;
      if (left + tip.offsetWidth > r.width) { left = x(best) * r.width / W - tip.offsetWidth - 12; }
      tip.style.left = Math.max(0, left) + 'px';
      tip.style.top = '8px';
    }
    hit.addEventListener('mousemove', show);
    hit.addEventListener('mouseleave', function () { cursor.setAttribute('visibility', 'hidden'); tip.style.display = 'none'; });
    hit.addEventListener('touchstart', function (e) { show(e.touches[0]); }, { passive: true });
  }

  function query() {
    var q = [];
    if (state.period !== 'latest') { q.push('period=' + encodeURIComponent(state.period)); }
    if (state.date && (state.period === 'hour' || state.period === 'day' || state.period === 'month')) {
      q.push('date=' + encodeURIComponent(state.date));
    }
    return url + (q.length ? (url.indexOf('?') < 0 ? '?' : '&') + q.join('&') : '');
  }
  function load() {
    fetch(query(), { credentials: 'same-origin', cache: 'no-store' })
      .then(function (r) { if (!r.ok) { throw new Error('http ' + r.status); } return r.json(); })
      .then(function (d) { if (d) { render(d); } })
      .catch(function () {
        /* keep the last picture, but say that it could not be refreshed */
        var t = document.getElementById('dwTime');
        if (t && t.textContent.indexOf('could not refresh') < 0) { t.textContent += ' \u00b7 \u26a0 could not refresh, showing the last data'; }
      });
  }
  function syncControls() {
    var usesDate = state.period === 'hour' || state.period === 'day' || state.period === 'month';
    if (inpDate) { inpDate.disabled = !usesDate; }
  }

  if (selPeriod) {
    selPeriod.addEventListener('change', function () { state.period = selPeriod.value; syncControls(); load(); });
  }
  if (inpDate) {
    inpDate.addEventListener('change', function () {
      state.date = inpDate.value; state.period = selPeriod ? selPeriod.value : state.period; load();
    });
  }
  if (btnApply) {
    btnApply.addEventListener('click', function () {
      state.period = selPeriod ? selPeriod.value : 'latest';
      state.date = inpDate ? inpDate.value : '';
      load();
    });
  }
  syncControls();
  load();
  setInterval(load, 60000);          // the backend stores a new reading every few minutes
})();
