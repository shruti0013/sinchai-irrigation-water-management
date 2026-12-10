/* Release charts - simple, read-only summaries drawn from /wrd/release-charts data.
   Data contract (unchanged): { cycles:[{no,status,start,available,final,actual|null}],
                                wuas:[{code,name,approved,actual,remaining,state,byCycle:{"<no>":mcm}}] } */
(function () {
  'use strict';

  var STATUS = { DRAFT: 'Draft', SCHEDULE_GENERATED: 'Schedule generated', CONFIRMED: 'Confirmed',
                 CLOSED: 'Closed', CANCELLED: 'Cancelled' };
  var MONTHS = ['Jan','Feb','Mar','Apr','May','Jun','Jul','Aug','Sep','Oct','Nov','Dec'];

  var data;
  try { data = JSON.parse(document.getElementById('rcData').textContent); }
  catch (e) { data = { cycles: [], wuas: [] }; }
  var cycles = data.cycles || [];
  var wuas = data.wuas || [];

  var printButton = document.getElementById('printReleaseCharts');
  if (printButton) {
    printButton.addEventListener('click', function () {
      document.body.dataset.wrdChartPrinting = '';
      var cleanup = function () {
        delete document.body.dataset.wrdChartPrinting;
        window.removeEventListener('afterprint', cleanup);
      };
      window.addEventListener('afterprint', cleanup);
      window.print();
    });
  }

  function el(tag, cls, text) {
    var n = document.createElement(tag);
    if (cls) { n.className = cls; }
    if (text != null) { n.textContent = text; }
    return n;
  }
  function shortName(name) {
    return String(name || '').replace(/\s+(?:Water User Association|WUA)\s*$/i, '').trim();
  }
  function fmt(v) {
    return Number(v).toLocaleString('en-IN', { maximumFractionDigits: 3 });
  }
  function pct(a, b) {
    if (!(b > 0)) { return 0; }
    return Math.max(0, Math.min(100, a / b * 100));
  }
  function niceDate(iso) {
    var p = String(iso || '').split('-');
    return p.length === 3 ? parseInt(p[2], 10) + ' ' + MONTHS[parseInt(p[1], 10) - 1] : '';
  }
  function empty(box, text) { box.appendChild(el('p', 'rc-empty', text)); }

  /* ---------- 1. status counts ---------- */
  var counts = document.getElementById('rcCounts');
  if (counts) {
    var n = { fulfilled: 0, partial: 0, pending: 0 };
    wuas.forEach(function (w) { if (n[w.state] != null) { n[w.state]++; } });
    [
      ['fulfilled', 'Fulfilled', 'All approved water released'],
      ['partial',   'Partially fulfilled', 'Some water released, some still to come'],
      ['pending',   'Pending', 'Nothing released yet']
    ].forEach(function (c) {
      var card = el('div', 'rc-count rc-' + c[0]);
      card.appendChild(el('div', 'rc-num', String(n[c[0]])));
      card.appendChild(el('div', 'rc-lbl', c[1]));
      card.appendChild(el('div', 'rc-sub', c[2]));
      counts.appendChild(card);
    });

    /* Remove the obsolete, cumulative season-plan KPI if an older view rendered it. */
    Array.prototype.forEach.call(counts.querySelectorAll('.rc-count'), function (card) {
      if (/planned\s+this\s+season/i.test(card.textContent || '')) {
        card.remove();
      }
    });
  }

  /* ---------- 2. approved / released / remaining by WUA ---------- */
  var chWua = document.getElementById('chWua');
  if (chWua) {
    if (!wuas.length) { empty(chWua, 'No WUA has approved water for this season yet.'); }
    else {
      var maxApproved = Math.max.apply(null, wuas.map(function (w) { return w.approved; })) || 1;
      wuas.forEach(function (w) {
        var row = el('div', 'rc-row');
        var name = el('div', 'rc-name');
        name.appendChild(el('strong', null, shortName(w.name)));
        name.appendChild(el('span', 'rc-code', 'WUA ' + w.code));
        row.appendChild(name);

        var track = el('div', 'rc-track');
        var bar = el('div', 'rc-bar');
        bar.style.width = (w.approved / maxApproved * 100) + '%';
        var released = el('div', 'rc-seg rc-seg-rel');
        released.style.width = pct(w.actual, w.approved) + '%';
        bar.appendChild(released);
        bar.appendChild(el('div', 'rc-seg rc-seg-rem'));
        bar.title = 'Approved ' + fmt(w.approved) + ' MCM, released ' + fmt(w.actual) +
                    ' MCM, remaining ' + fmt(w.remaining) + ' MCM';
        track.appendChild(bar);
        row.appendChild(track);

        var info = el('div', 'rc-info');
        info.appendChild(el('strong', 'rc-pct', pct(w.actual, w.approved).toFixed(1) + '%'));
        info.appendChild(el('span', 'rc-fig', fmt(w.actual) + ' released of ' + fmt(w.approved) + ' MCM'));
        info.title = bar.title;
        row.appendChild(info);
        chWua.appendChild(row);
      });
    }
  }

  /* ---------- 3. each cycle: available / scheduled / released ---------- */
  var chCycle = document.getElementById('chCycle');
  if (chCycle) {
    if (!cycles.length) { empty(chCycle, 'No active cycles for this season yet.'); }
    else {
      var maxWater = 1;
      cycles.forEach(function (c) {
        maxWater = Math.max(maxWater, c.available, c.final, c.actual == null ? 0 : c.actual);
      });
      cycles.forEach(function (c) {
        var box = el('div', 'rc-cycle');
        var head = el('div', 'rc-chead');
        head.appendChild(el('strong', null, 'Cycle ' + c.no));
        head.appendChild(el('span', 'rc-badge st-' + String(c.status).toLowerCase(), STATUS[c.status] || c.status));
        head.appendChild(el('span', 'rc-cdate', 'from ' + niceDate(c.start)));
        box.appendChild(head);
        [
          ['Available', c.available, 'rc-av'],
          ['Scheduled', c.final, 'rc-sc'],
          ['Released', c.actual, 'rc-rl']
        ].forEach(function (b) {
          var line = el('div', 'rc-line');
          line.appendChild(el('span', 'rc-lname', b[0]));
          var t = el('div', 'rc-track');
          if (b[1] != null) {
            var f = el('div', 'rc-fill ' + b[2]);
            f.style.width = (b[1] / maxWater * 100) + '%';
            t.appendChild(f);
          }
          line.appendChild(t);
          line.appendChild(el('span', 'rc-val', b[1] == null ? '\u2014' : fmt(b[1]) + ' MCM'));
          box.appendChild(line);
        });
        chCycle.appendChild(box);
      });
    }
  }

  /* ---------- 4. release history matrix ---------- */
  var chHist = document.getElementById('chHist');
  if (chHist) {
    if (!wuas.length || !cycles.length) { chHist.parentNode.replaceWith(el('p', 'rc-empty', 'No releases to show yet.')); }
    else {
      var thead = el('thead');
      var hr = el('tr');
      hr.appendChild(el('th', null, 'WUA'));
      cycles.forEach(function (c) {
        var th = el('th', 'num');
        th.appendChild(document.createTextNode('Cycle ' + c.no));
        th.appendChild(el('div', 'rc-hsub', STATUS[c.status] || c.status));
        hr.appendChild(th);
      });
      hr.appendChild(el('th', 'num', 'Total (closed)'));
      thead.appendChild(hr);
      chHist.appendChild(thead);

      var tbody = el('tbody');
      wuas.forEach(function (w) {
        var tr = el('tr');
        tr.appendChild(el('td', null, shortName(w.name) + ' (' + w.code + ')'));
        cycles.forEach(function (c) {
          var v = w.byCycle ? w.byCycle[String(c.no)] : undefined;
          var cell = el('td', 'num', v == null ? '\u2014' : fmt(v));
          if (v != null && v > 0) {
            var strength = Math.min(0.72, 0.12 + Math.sqrt(v / Math.max(1, w.actual)) * 0.62);
            cell.style.backgroundColor = 'rgba(0, 134, 109, ' + strength + ')';
          }
          tr.appendChild(cell);
        });
        tr.appendChild(el('td', 'num rc-total', fmt(w.actual)));
        tbody.appendChild(tr);
      });
      chHist.appendChild(tbody);
    }
  }
})();
