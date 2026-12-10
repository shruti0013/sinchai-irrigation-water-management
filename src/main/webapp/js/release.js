/* Dam trend chart, live schedule totals, and confirm prompts for the release pages. */
(function () {
  'use strict';

  // ---------------------------------------------------------------- confirm prompts
  document.querySelectorAll('form[data-confirm]').forEach(function (f) {
    f.addEventListener('submit', function (e) {
      if (!window.confirm(f.getAttribute('data-confirm'))) { e.preventDefault(); }
    });
  });
  document.querySelectorAll('button[data-confirm]').forEach(function (b) {
    b.addEventListener('click', function (e) {
      if (!window.confirm(b.getAttribute('data-confirm'))) { e.preventDefault(); }
    });
  });

  // ---------------------------------------------------------------- new-cycle form: read-only cycle number
  var noEl = document.getElementById('cycleNo');
  var jsonEl = document.getElementById('nextNumbers');
  if (noEl && jsonEl) {
    var next = JSON.parse(jsonEl.textContent || '{}');
    var seasonEl = document.getElementById('season');
    var yearEl = document.getElementById('seasonYear');
    var setNo = function () { noEl.value = next[seasonEl.value + '|' + yearEl.value] || 1; };
    seasonEl.addEventListener('change', setNo);
    yearEl.addEventListener('input', setNo);
    setNo();
  }

  // ---------------------------------------------------------------- WUA selection + water to allocate (Draft)
  var calc = document.getElementById('relCalc');
  if (calc && calc.getAttribute('data-live') === '1') {
    var avail = parseFloat(calc.getAttribute('data-available')) || 0;
    var rows = document.querySelectorAll('tr[data-remaining]');
    var f3 = function (v) { return (Math.round(v * 1000) / 1000).toFixed(3); };
    var recalc = function () {
      var rem = 0, cnt = 0;
      rows.forEach(function (r) {
        var chk = r.querySelector('.sel-chk');
        var remaining = parseFloat(r.getAttribute('data-remaining')) || 0;
        if (chk && chk.checked && remaining > 0) { rem += remaining; cnt++; }
      });
      var alloc = Math.min(avail, rem);
      document.getElementById('calcCount').textContent = cnt;
      document.getElementById('calcRem').textContent = f3(rem);
      document.getElementById('calcAlloc').textContent = f3(alloc);
      document.getElementById('calcLeft').textContent = f3(avail - alloc);
    };
    rows.forEach(function (r) {
      var chk = r.querySelector('.sel-chk');
      if (!chk) { return; }
      chk.addEventListener('change', function () {
        var inp = r.querySelector('input[data-sum="proposed"]');
        var label = chk.parentNode.querySelector('span');
        if (label) { label.textContent = chk.checked ? 'Yes' : 'No'; }
        r.classList.toggle('is-off', !chk.checked);
        if (inp) {
          inp.readOnly = !chk.checked;
          if (!chk.checked) { inp.value = ''; }
          inp.dispatchEvent(new Event('input'));
        }
        recalc();
      });
    });
    recalc();
  }

  // Actual-release selection: unchecked WUAs are submitted as zero by the servlet.
  document.querySelectorAll('tr[data-remaining]').forEach(function (r) {
    var chk = r.querySelector('.actual-sel-chk');
    var inp = r.querySelector('input[data-sum="actual"]');
    if (!chk || !inp) { return; }
    var sync = function () {
      var label = chk.parentNode.querySelector('span');
      if (label) { label.textContent = chk.checked ? 'Yes' : 'No'; }
      r.classList.toggle('is-off', !chk.checked);
      inp.readOnly = !chk.checked;
      if (!chk.checked) { inp.value = '0'; inp.dispatchEvent(new Event('input')); }
      else if (inp.value === '0') { inp.value = ''; inp.dispatchEvent(new Event('input')); }
    };
    chk.addEventListener('change', sync);
    sync();
  });

  // Validate actual releases as each value is committed, preserving other WUA rows.
  var actualInputs = Array.prototype.slice.call(document.querySelectorAll('input[data-sum="actual"]'));
  if (actualInputs.length) {
    var totalBox = document.getElementById('relTotal');
    var available = totalBox ? (parseFloat(totalBox.getAttribute('data-available')) || 0) : Infinity;
    actualInputs.forEach(function (inp) {
      var row = inp.closest('tr');
      var msg = row && row.querySelector('.actual-feedback');
      inp.addEventListener('change', function () {
        if (msg) { msg.textContent = ''; msg.classList.remove('bad'); }
        var value = parseFloat(inp.value);
        if (isNaN(value)) { return; }
        var perWuaMax = parseFloat(inp.getAttribute('max'));
        var otherTotal = actualInputs.reduce(function (sum, other) {
          if (other === inp) return sum;
          var v = parseFloat(other.value); return sum + (isNaN(v) ? 0 : v);
        }, 0);
        var maxNow = Math.min(perWuaMax, Math.max(0, available - otherTotal));
        if (value > maxNow + 0.000001) {
          var corrected = Math.floor(maxNow * 1000) / 1000;
          if (window.confirm('This amount exceeds the remaining approved need or cycle water. Set this WUA to the maximum currently available (' + corrected.toFixed(3) + ' MCM)? Other WUA values will stay as entered.')) {
            inp.value = corrected.toFixed(3);
            if (msg) msg.textContent = 'Adjusted to the amount available for this WUA.';
          } else {
            inp.value = '';
            if (msg) msg.textContent = 'Amount cleared. Other WUA values were kept.';
          }
          if (msg) msg.classList.add('bad');
          return;
        }
        var plan = parseFloat(inp.getAttribute('data-plan')) || 0;
        if (value > plan + 0.000001 && !window.confirm('This is above the planned amount (' + plan.toFixed(3) + ' MCM). Save the higher actual amount? It must still fit the approved need and total cycle availability.')) {
          inp.value = plan > 0 ? plan.toFixed(3) : '';
          if (msg) { msg.textContent = 'Kept at the planned amount.'; msg.classList.add('bad'); }
        }
      });
    });
    var actualForm = actualInputs[0].form;
    if (actualForm) actualForm.addEventListener('submit', function (event) {
      var sum = actualInputs.reduce(function (total, inp) { var v = parseFloat(inp.value); return total + (isNaN(v) ? 0 : v); }, 0);
      var invalid = actualInputs.some(function (inp) {
        var v = parseFloat(inp.value), m = parseFloat(inp.getAttribute('max'));
        return !isNaN(v) && (v < 0 || v > m + 0.000001);
      });
      if (invalid || sum > available + 0.000001) {
        event.preventDefault();
        var badInput = actualInputs.find(function (inp) { var v = parseFloat(inp.value), m = parseFloat(inp.getAttribute('max')); return !isNaN(v) && (v > m + 0.000001); }) || actualInputs[0];
        var feedback = badInput.closest('tr')?.querySelector('.actual-feedback');
        if (feedback) { feedback.textContent = 'Correct this amount before saving. Cycle total cannot exceed ' + available.toFixed(3) + ' MCM.'; feedback.classList.add('bad'); }
        badInput.focus();
      }
    });
  }

  // ---------------------------------------------------------------- expected remaining after release (live, Draft)
  document.querySelectorAll('tr[data-remaining]').forEach(function (r) {
    var inp = r.querySelector('input[data-sum="proposed"]');
    var out = r.querySelector('.exp');
    if (!inp || !out) { return; }
    var remaining = parseFloat(r.getAttribute('data-remaining')) || 0;
    var upd = function () {
      var v = parseFloat(inp.value);
      out.textContent = Math.max(0, remaining - (isNaN(v) ? 0 : v)).toFixed(3);
    };
    inp.addEventListener('input', upd);
    upd();
  });


  // ---------------------------------------------------------------- schedule totals
  var box = document.getElementById('relTotal');
  if (box) {
    var available = parseFloat(box.getAttribute('data-available')) || 0;
    var mode = box.getAttribute('data-mode');
    var inputs = document.querySelectorAll('input[data-sum="' + mode + '"]');
    var sumEl = document.getElementById('relSum');
    var leftEl = document.getElementById('relLeft');
    var bar = document.getElementById('relBar');

    var update = function () {
      var total = 0;
      inputs.forEach(function (inp) {
        var v = parseFloat(inp.value);
        if (!isNaN(v)) { total += v; }
        var max = parseFloat(inp.getAttribute('max'));
        inp.classList.toggle('bad', !isNaN(v) && (v < 0 || (!isNaN(max) && v > max + 1e-9)));
      });
      var left = available - total;
      sumEl.textContent = total.toFixed(3);
      leftEl.textContent = left >= -1e-9
        ? left.toFixed(3) + ' MCM still ' + (mode === 'proposed' ? 'unscheduled' : 'unreleased')
        : 'Over by ' + Math.abs(left).toFixed(3) + ' MCM';
      box.classList.toggle('over', left < -1e-9);
      var pct = available > 0 ? Math.min(100, total * 100 / available) : 0;
      bar.style.width = pct + '%';
      bar.classList.toggle('over', left < -1e-9);
    };
    inputs.forEach(function (inp) { inp.addEventListener('input', update); });
    update();
  }

  // ---------------------------------------------------------------- dam trend chart
  var holder = document.getElementById('damChart');
  var dataEl = document.getElementById('damData');
  if (!holder || !dataEl) { return; }

  var pts = JSON.parse(dataEl.textContent).pts;     // [date, level, live, pct, prevLive, prevPct]
  var MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  function two(v) { return (v < 10 ? '0' : '') + v; }
  // "2026-10-29 18:18" -> parts + a comparable number (the real observation time)
  var times = pts.map(function (p) {
    var m = /^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})/.exec(p[0]);
    return { y: +m[1], mo: +m[2], d: +m[3], h: +m[4], mi: +m[5], t: Date.UTC(+m[1], +m[2] - 1, +m[3], +m[4], +m[5]) };
  });
  var multiDay = times.length > 0 && (times[0].d !== times[times.length - 1].d || times[0].mo !== times[times.length - 1].mo || times[0].y !== times[times.length - 1].y);
  function axisText(o) { return (multiDay ? two(o.d) + ' ' + MONTHS[o.mo - 1] + ' ' : '') + two(o.h) + ':' + two(o.mi); }
  function fullText(o) { return two(o.d) + ' ' + MONTHS[o.mo - 1] + ' ' + o.y + ', ' + two(o.h) + ':' + two(o.mi); }
  var metrics = {
    pct:   { now: 3, prev: 5, unit: '%',   label: 'Live storage', dec: 1, fixed: [0, 100] },
    live:  { now: 2, prev: 4, unit: ' MCM', label: 'Live storage', dec: 1 },
    level: { now: 1, prev: -1, unit: ' m',  label: 'Reservoir level', dec: 2 }
  };
  var current = 'pct';
  var NS = 'http://www.w3.org/2000/svg';
  var W = 860, H = 300, L = 54, R = 16, T = 14, B = 34;

  function el(name, attrs, parent) {
    var n = document.createElementNS(NS, name);
    Object.keys(attrs || {}).forEach(function (k) { n.setAttribute(k, attrs[k]); });
    if (parent) { parent.appendChild(n); }
    return n;
  }

  function draw() {
    if (holder.closest('.workspace')) {
      W = Math.max(300, holder.clientWidth);
      H = Math.max(110, holder.clientHeight);
      L = 39; R = 15; T = 10; B = 24;
    }
    var m = metrics[current];
    holder.innerHTML = '';
    holder.style.position = 'relative';

    var vals = [];
    pts.forEach(function (p) { vals.push(p[m.now]); if (m.prev >= 0) { vals.push(p[m.prev]); } });
    var lo, hi;
    if (m.fixed) { lo = m.fixed[0]; hi = m.fixed[1]; }
    else {
      lo = Math.min.apply(null, vals); hi = Math.max.apply(null, vals);
      var pad = (hi - lo) * 0.12 || 1; lo -= pad; hi += pad;
      if (current === 'live') { lo = Math.max(0, lo); }
    }

    var n = pts.length;
    var t0 = n ? times[0].t : 0, t1 = n ? times[n - 1].t : 0;
    function x(i) { return L + (n === 1 || t1 === t0 ? (W - L - R) / 2 : (times[i].t - t0) * (W - L - R) / (t1 - t0)); }
    function y(v) { return T + (hi - v) * (H - T - B) / (hi - lo); }

    var svg = el('svg', { viewBox: '0 0 ' + W + ' ' + H, role: 'img' }, holder);

    // horizontal grid + y labels
    for (var g = 0; g <= 4; g++) {
      var gv = lo + (hi - lo) * g / 4;
      el('line', { x1: L, x2: W - R, y1: y(gv), y2: y(gv), 'class': 'grid' }, svg);
      var t = el('text', { x: L - 8, y: y(gv) + 4, 'text-anchor': 'end', 'class': 'axis' }, svg);
      t.textContent = gv.toFixed(m.fixed ? 0 : (current === 'level' ? 1 : 0));
    }
    // x labels: real observation times, never overlapping, never the same text twice in a row
    var texts = times.map(axisText);
    var maxLen = texts.reduce(function (mx, tt) { return Math.max(mx, tt.length); }, 0);
    var minGap = Math.max(maxLen * 6.6 + 18, (W - L - R) / 20);
    var shown = [];
    for (var k = 0; k < n; k++) {
      var last = shown.length ? shown[shown.length - 1] : null;
      if (last && (x(k) - x(last.i) < minGap || texts[k] === last.text)) { continue; }
      shown.push({ i: k, text: texts[k] });
    }
    if (shown.length && shown[shown.length - 1].i !== n - 1 && texts[n - 1] !== shown[shown.length - 1].text) {
      if (x(n - 1) - x(shown[shown.length - 1].i) < minGap && shown.length > 1) { shown.pop(); }
      shown.push({ i: n - 1, text: texts[n - 1] });
    }
    shown.forEach(function (sh) {
      var a = 'middle';
      if (x(sh.i) - L < maxLen * 3.3) { a = 'start'; }
      if (W - R - x(sh.i) < maxLen * 3.3) { a = 'end'; }
      var tx = el('text', { x: x(sh.i), y: H - 10, 'text-anchor': a, 'class': 'axis' }, svg);
      tx.textContent = sh.text;
    });

    // a stretch with no stored readings is drawn as a break, not as a straight line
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

    function path(idx) {
      return segs.map(function (sg) {
        return sg.map(function (i, k) { return (k ? 'L' : 'M') + x(i).toFixed(1) + ' ' + y(pts[i][idx]).toFixed(1); }).join(' ');
      }).join(' ');
    }
    function areaPath(idx) {
      return segs.map(function (sg) {
        var a = sg[0], b = sg[sg.length - 1];
        return sg.map(function (i, k) { return (k ? 'L' : 'M') + x(i).toFixed(1) + ' ' + y(pts[i][idx]).toFixed(1); }).join(' ')
          + ' L' + x(b).toFixed(1) + ' ' + y(lo).toFixed(1) + ' L' + x(a).toFixed(1) + ' ' + y(lo).toFixed(1) + ' Z';
      }).join(' ');
    }

    el('path', { d: areaPath(m.now), 'class': 'area-now' }, svg);
    if (m.prev >= 0) { el('path', { d: path(m.prev), 'class': 'line-prev' }, svg); }
    el('path', { d: path(m.now), 'class': 'line-now' }, svg);
    segs.forEach(function (sg) {
      if (sg.length === 1 && n > 1) { el('circle', { cx: x(sg[0]), cy: y(pts[sg[0]][m.now]), r: 3, 'class': 'dot' }, svg); }
    });

    var cursor = el('line', { y1: T, y2: H - B, 'class': 'cursor', visibility: 'hidden' }, svg);
    var dot = el('circle', { r: 5, 'class': 'dot', visibility: 'hidden' }, svg);
    var tip = document.createElement('div');
    tip.className = 'rel-tip'; tip.style.display = 'none';
    holder.appendChild(tip);

    var hit = el('rect', { x: L, y: T, width: W - L - R, height: H - T - B, 'class': 'hit' }, svg);

    function show(evt) {
      var r = svg.getBoundingClientRect();
      var px = (evt.clientX - r.left) * W / r.width;
      var i = 0, bd = Infinity;
      for (var q = 0; q < n; q++) { var dd = Math.abs(x(q) - px); if (dd < bd) { bd = dd; i = q; } }
      var p = pts[i];
      cursor.setAttribute('x1', x(i)); cursor.setAttribute('x2', x(i)); cursor.setAttribute('visibility', 'visible');
      dot.setAttribute('cx', x(i)); dot.setAttribute('cy', y(p[m.now])); dot.setAttribute('visibility', 'visible');

      var html = '<b>' + fullText(times[i]) + '</b><br>This year: ' + p[m.now].toFixed(m.dec) + m.unit;
      if (m.prev >= 0) { html += '<br>Last year: ' + p[m.prev].toFixed(m.dec) + m.unit; }
      tip.innerHTML = html;
      tip.style.display = 'block';
      var left = x(i) * r.width / W + 12;
      if (left + tip.offsetWidth > r.width) { left = x(i) * r.width / W - tip.offsetWidth - 12; }
      tip.style.left = left + 'px';
      tip.style.top = Math.max(0, y(p[m.now]) * r.height / H - 40) + 'px';
    }
    function hide() { cursor.setAttribute('visibility', 'hidden'); dot.setAttribute('visibility', 'hidden'); tip.style.display = 'none'; }
    hit.addEventListener('mousemove', show);
    hit.addEventListener('mouseleave', hide);
    hit.addEventListener('touchstart', function (e) { show(e.touches[0]); }, { passive: true });
    hit.addEventListener('touchmove', function (e) { show(e.touches[0]); }, { passive: true });
  }

  document.querySelectorAll('.rel-tab').forEach(function (b) {
    b.addEventListener('click', function () {
      current = b.getAttribute('data-metric');
      document.querySelectorAll('.rel-tab').forEach(function (o) { o.classList.toggle('active', o === b); });
      var legendPrev = document.querySelector('.rel-legend');
      if (legendPrev) { legendPrev.style.visibility = 'visible'; }
      draw();
    });
  });

  // re-theme / resize safe: pure CSS variables, but redraw on resize for tooltip offsets
  if (holder.closest('.workspace')) new ResizeObserver(draw).observe(holder);
  draw();
})();
