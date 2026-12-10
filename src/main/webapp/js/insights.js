/* Insights page: assistant, forecast, scenarios, optimiser, risk flags, reports and audit.
   Everything is drawn from the JSON of /wrd/insights/api/*. Text from the server is always put in with textContent (never as HTML). */
(function () {
  'use strict';

  var ctx = document.body.getAttribute('data-ctx') || '';
  var csrf = document.body.getAttribute('data-csrf') || '';
  var meta = null, season = null, year = null, tab = document.body.getAttribute('data-page') || 'assistant';
  var TABS = [['assistant', 'Ask'], ['forecast', 'Demand forecast'], ['scenarios', 'Scenarios'], ['optimiser', 'Allocation rules'], ['risk', 'Risk flags'], ['reports', 'Reports & audit']];

  // ---------------------------------------------------------------- small helpers
  function h(tag, props, kids) {
    var e = document.createElement(tag);
    Object.keys(props || {}).forEach(function (k) {
      if (k === 'class') { e.className = props[k]; }
      else if (k === 'text') { e.textContent = props[k]; }
      else if (k.indexOf('on') === 0) { e.addEventListener(k.slice(2), props[k]); }
      else if (props[k] !== false && props[k] != null) { e.setAttribute(k, props[k] === true ? '' : props[k]); }
    });
    (kids || []).forEach(function (c) { if (c != null) { e.appendChild(typeof c === 'string' ? document.createTextNode(c) : c); } });
    return e;
  }
  function clear(e) { while (e.firstChild) { e.removeChild(e.firstChild); } return e; }
  function f3(n) { return n == null || isNaN(n) ? '' : Number(n).toFixed(3); }
  function f1(n) { return n == null || isNaN(n) ? '' : Number(n).toFixed(1); }
  function td(v, num) { return h('td', { class: num ? 'num' : '' }, [v == null ? '' : (typeof v === 'object' ? v : String(v))]); }
  function qs(o) {
    return Object.keys(o || {}).filter(function (k) { return o[k] !== undefined && o[k] !== null && o[k] !== ''; })
      .map(function (k) { return encodeURIComponent(k) + '=' + encodeURIComponent(o[k]); }).join('&');
  }
  function api(path, params, post) {
    var url = ctx + '/wrd/insights/api/' + path, opt = { credentials: 'same-origin', headers: { 'Accept': 'application/json' } };
    if (post) {
      opt.method = 'POST';
      opt.headers['Content-Type'] = 'application/x-www-form-urlencoded';
      opt.body = qs(Object.assign({ csrf: csrf }, params));
    } else if (params) { url += '?' + qs(params); }
    return fetch(url, opt).then(function (r) {
      return r.json().catch(function () { return { error: 'The server sent an unexpected reply (' + r.status + ').' }; }).then(function (j) {
        if (!r.ok || (j && j.error)) { throw new Error((j && j.error) || ('Request failed (' + r.status + ')')); }
        return j;
      });
    });
  }
  function msg(text, kind) { return h('div', { class: 'ins-msg ' + (kind || '') }, [text]); }
  function card(title, sub) {
    var body = h('div', {});
    var c = h('section', { class: 'ins-card' }, [h('h2', { text: title }), sub ? h('p', { class: 'ins-muted', text: sub }) : null, body]);
    return { el: c, body: body };
  }
  function stat(label, value) { return h('div', { class: 'ins-stat' }, [h('span', { text: label }), h('b', { text: value })]); }
  function bar(pct, cls) { return h('div', { class: 'ins-bar ' + (cls || '') }, [h('i', { style: 'width:' + Math.max(0, Math.min(100, pct || 0)).toFixed(1) + '%' })]); }
  function table(cols, rows) {
    var head = h('tr', {}, cols.map(function (c) { return h('th', { class: c.num ? 'num' : '' }, [c.h]); }));
    var t = h('table', { class: 'ins-table' }, [h('thead', {}, [head]), h('tbody', {}, rows)]);
    return h('div', { class: 'ins-tablewrap' }, [t]);
  }
  function field(label, input, wide) { return h('label', { class: 'ins-field' + (wide ? ' wide' : '') }, [label, input]); }
  function select(opts, value) {
    var s = h('select', {});
    opts.forEach(function (o) { var op = h('option', { value: o[0] }, [o[1]]); if (String(o[0]) === String(value)) { op.setAttribute('selected', ''); } s.appendChild(op); });
    return s;
  }
  function download(type, params, label, cls) {
    return h('a', { class: 'ins-btn sc-export-icon sc-export-csv ' + (cls || 'ghost'), title: label, 'aria-label': label, href: ctx + '/wrd/insights/export?' + qs(Object.assign({ type: type }, params)), target: params && params.format === 'html' ? '_blank' : null }, []);
  }
  function seasonParams() { return { season: season, year: year }; }
  function fail(e, into) { clear(into).appendChild(msg(e.message || String(e), 'error')); }

  // ---------------------------------------------------------------- shell: tabs + season selector
  function renderTabs() {
    var nav = clear(document.getElementById('insTabs'));
    TABS.forEach(function (t) {
      nav.appendChild(h('button', { type: 'button', class: 'ins-tab' + (t[0] === tab ? ' active' : ''), onclick: function () { tab = t[0]; renderTabs(); renderBody(); } }, [t[1]]));
    });
  }
  function renderSeason() {
    var box = clear(document.getElementById('insSeason'));
    var sy = meta.seasonYears || [];
    if (!sy.length) { box.appendChild(h('span', { class: 'ins-muted', text: 'No release cycles exist yet, so season-based pages are empty.' })); return; }
    var sel = select(sy.map(function (x) { return [x[0] + '|' + x[1], x[0] + ' ' + x[1]]; }), season + '|' + year);
    sel.addEventListener('change', function () { var p = sel.value.split('|'); season = p[0]; year = Number(p[1]); renderBody(); });
    box.appendChild(h('label', {}, ['Season: ']));
    box.appendChild(sel);
    box.appendChild(h('span', { class: 'ins-muted', text: 'Used by every tab except the assistant, which understands seasons typed in the question.' }));
  }
  function renderBody() {
    var root = clear(document.getElementById('insBody'));
    var fn = { assistant: assistantTab, forecast: forecastTab, scenarios: scenariosTab, optimiser: optimiserTab, risk: riskTab, reports: reportsTab }[tab] || assistantTab;
    try { fn(root); } catch (e) { root.appendChild(msg('This page could not be drawn: ' + e.message, 'error')); }
  }

  // ---------------------------------------------------------------- 1. assistant
  var EXAMPLES = ['How much water is left for WUA 02?', 'Which WUAs are fulfilled?', 'Which WUAs are at risk of a shortfall?', 'Show the release cycles', 'How much water is available in cycle 5?', 'What is the dam level?', 'Give me the overall status'];
  function assistantTab(root) {
    var c = card('Ask a question', 'Answers come straight from the database, read-only. No question can change anything. Each answer says which query it used.');
    var chat = h('div', { class: 'ins-chat', id: 'insChat' });
    var input = h('input', { type: 'text', maxlength: '300', placeholder: 'For example: how much water is left for WUA 02?', 'aria-label': 'Your question' });
    var go = h('button', { type: 'button', class: 'ins-btn' }, ['Ask']);
    function say(q) {
      q = (q || input.value).trim();
      if (!q) { return; }
      input.value = '';
      chat.appendChild(h('div', { class: 'ins-q', text: q }));
      var holder = h('div', { class: 'ins-a' }, ['Looking it up...']);
      chat.appendChild(holder);
      chat.scrollTop = chat.scrollHeight;
      api('assistant', { q: q }, true).then(function (a) {
        clear(holder).appendChild(h('div', { text: a.text }));
        if (a.rows && a.rows.length) {
          var cols = (a.columns || []).map(function (x) { return { h: x }; });
          holder.appendChild(table(cols, a.rows.map(function (r) { return h('tr', {}, r.map(function (v) { return td(v); })); })));
        }
        if (a.used && a.used.length) { holder.appendChild(h('div', { class: 'used', text: 'Based on: ' + a.used.join(', ') })); }
        chat.scrollTop = chat.scrollHeight;
      }).catch(function (e) { clear(holder).appendChild(msg(e.message, 'error')); });
    }
    go.addEventListener('click', function () { say(); });
    input.addEventListener('keydown', function (e) { if (e.key === 'Enter') { say(); } });
    c.body.appendChild(chat);
    c.body.appendChild(h('div', { class: 'ins-ask' }, [input, go]));
    c.body.appendChild(h('div', { class: 'ins-chips' }, EXAMPLES.map(function (x) { return h('button', { type: 'button', class: 'ins-chip', onclick: function () { say(x); } }, [x]); })));
    root.appendChild(c.el);
  }

  // ---------------------------------------------------------------- 2. forecast
  function forecastTab(root) {
    if (!season) { root.appendChild(msg('Create a release cycle first.')); return; }
    var c = card('Demand forecast per WUA', 'Estimates the approved quantity of ' + season + ' ' + year + ' from the same season of earlier years. With fewer than 4 earlier seasons it is only an indication, and the table says so.');
    var rain = h('input', { type: 'number', min: '0', max: '10000', step: '1', placeholder: 'optional, mm' });
    var out = h('div', {});
    var run = h('button', { type: 'button', class: 'ins-btn' }, ['Forecast']);
    function load() {
      clear(out).appendChild(h('p', { class: 'ins-muted', text: 'Working...' }));
      api('forecast', Object.assign(seasonParams(), { rain: rain.value }), false).then(function (d) {
        clear(out);
        if (!d.rows.length) { out.appendChild(msg('No WUA has an entitlement or earlier approved quantity for this season type.')); return; }
        var rows = d.rows.map(function (r) {
          var hist = r.history.length ? r.history.map(function (p) { return p.year + ': ' + f1(p.demand); }).join('  ·  ') : 'none';
          return h('tr', {}, [td(r.name + ' (' + r.code + ')'), td(hist), td(f1(r.value), true), td(f1(r.low) + ' to ' + f1(r.high), true),
            td(r.entitlement == null ? '' : f1(r.entitlement), true), td(r.confidence), td(r.method + (r.mape != null ? ' · past error ' + f1(r.mape) + ' %' : ''))]);
        });
        out.appendChild(table([{ h: 'WUA' }, { h: 'Earlier seasons (MCM)' }, { h: 'Forecast (MCM)', num: true }, { h: 'Range (MCM)', num: true }, { h: 'Entitlement', num: true }, { h: 'Confidence' }, { h: 'Method' }], rows));
        var notes = d.rows.filter(function (r) { return r.note; }).slice(0, 1);
        if (notes.length) { out.appendChild(h('p', { class: 'ins-muted', text: notes[0].note })); }
        var known = Object.keys(d.rainfall || {});
        out.appendChild(h('p', { class: 'ins-muted', text: known.length ? 'Rainfall known for ' + known.map(function (y) { return y + ' (' + d.rainfall[y] + ' mm)'; }).join(', ') + '. Rainfall is used only when at least 4 seasons have it.' : 'No rainfall is stored yet, so only past demand is used.' }));
      }).catch(function (e) { fail(e, out); });
    }
    run.addEventListener('click', load);
    c.body.appendChild(h('div', { class: 'ins-row' }, [field('Expected rainfall of ' + year + ' (mm)', rain), run]));
    c.body.appendChild(out);
    root.appendChild(c.el);

    var w = card('Rainfall of a season', 'Type the rainfall of a season to help the forecast (for example from IMD or NASA POWER). Existing values are replaced.');
    var wy = h('input', { type: 'number', min: '2000', max: '2100', value: String(year - 1) }), wm = h('input', { type: 'number', min: '0', max: '10000', step: '0.1' });
    var info = h('div', {});
    var save = h('button', { type: 'button', class: 'ins-btn' }, ['Save rainfall']);
    save.addEventListener('click', function () {
      api('weather', { season: season, year: wy.value, rain: wm.value }, true).then(function () { clear(info).appendChild(msg('Saved.', 'good')); }).catch(function (e) { fail(e, info); });
    });
    w.body.appendChild(h('div', { class: 'ins-row' }, [field('Year', wy), field('Rainfall (mm) in the ' + season + ' season', wm), save]));
    w.body.appendChild(info);
    root.appendChild(w.el);
  }

  // ---------------------------------------------------------------- 3. scenarios
  var KIND_DEFAULTS = { normal: { factor: 100, factors: '' }, reduced: { factor: 80, factors: '' }, drought: { factor: 50, factors: '' }, seasonal: { factor: 100, factors: '100,100,80,60' }, custom: { factor: 100, factors: '' } };

  function resultView(r, container) {
    clear(container);
    container.appendChild(h('div', { class: 'ins-stats' }, [
      stat('Delivered of approved', f1(r.overallPct) + ' %'), stat('Still unmet', f3(r.totalRemaining) + ' MCM'),
      stat('Lowest WUA', f1(r.minPct) + ' %'), stat('Fairness (1 = equal)', Number(r.jain).toFixed(3)),
      stat('WUAs fulfilled / partly / none', r.fulfilled + ' / ' + r.partial + ' / ' + r.nothing), stat('Normal water per cycle', f3(r.baseWater) + ' MCM')]));
    container.appendChild(h('h3', { text: 'Cycle by cycle' }));
    container.appendChild(table([{ h: 'Cycle' }, { h: 'Supply %', num: true }, { h: 'Available', num: true }, { h: 'Allocated', num: true }, { h: 'Unallocated', num: true }],
      r.cycles.map(function (c) { return h('tr', {}, [td(c.no), td(f1(c.factor), true), td(f3(c.available), true), td(f3(c.allocated), true), td(f3(c.unallocated), true)]); })));
    container.appendChild(h('h3', { text: 'WUA by WUA' }));
    container.appendChild(table([{ h: 'WUA' }, { h: 'Approved', num: true }, { h: 'Released before', num: true }, { h: 'Delivered in scenario', num: true }, { h: 'Remaining', num: true }, { h: '% fulfilled' }],
      r.wuas.map(function (w) { return h('tr', {}, [td(w.name + ' (' + w.code + ')'), td(f3(w.approved), true), td(f3(w.before), true), td(f3(w.actual), true), td(f3(w.remaining), true), td(h('div', {}, [f1(w.pct) + ' %', bar(w.pct)]))]); })));
  }

  function scenariosTab(root) {
    if (!season) { root.appendChild(msg('Create a release cycle first.')); return; }
    var list = card('Saved scenarios', 'A scenario says how much water each remaining cycle gets (as % of normal) and which rule shares it. Running one plays the rest of ' + season + ' ' + year + ' forward on paper; no real cycle is touched.');
    var result = card('Result', 'Choose "Run" on a scenario.');
    var form = card('Scenario builder', 'Create a new scenario, or press Edit on a saved one. "Normal water per cycle" 0 means: just enough water for everything still needed.');
    var cmp = card('Compare two scenarios', 'Side by side, with the difference in % of approved water fulfilled for every WUA. The same comparison can be shown on the map (Scenario button on the map toolbar).');
    var listBox = h('div', {}), resBox = h('div', {}), cmpBox = h('div', {});
    list.body.appendChild(listBox); result.body.appendChild(resBox); cmp.body.appendChild(cmpBox);

    var f = { id: h('input', { type: 'hidden' }), name: h('input', { type: 'text', maxlength: '80', placeholder: 'e.g. Drought 60 %' }),
      kind: select([['normal', 'Normal'], ['reduced', 'Reduced'], ['drought', 'Drought'], ['seasonal', 'Seasonal pattern'], ['custom', 'Custom']], 'custom'),
      factor: h('input', { type: 'number', min: '0', max: '300', step: '1', value: '100' }),
      factors: h('input', { type: 'text', placeholder: '100,100,80,60  (optional)' }),
      cycles: h('input', { type: 'number', min: '0', max: '60', value: '4' }), base: h('input', { type: 'number', min: '0', step: '0.001', value: '0' }),
      rule: select((meta.rules || []).map(function (r) { return [r.id, r.label]; }), 'PROPORTIONAL'),
      efficiency: h('input', { type: 'number', min: '0', max: '100', value: '100' }), minRelease: h('input', { type: 'number', min: '0', step: '0.001', value: '0' }),
      tailBoost: h('input', { type: 'number', min: '0', step: '0.1', value: '0' }), notes: h('input', { type: 'text', maxlength: '200' }) };
    f.kind.addEventListener('change', function () { var d = KIND_DEFAULTS[f.kind.value]; if (d) { f.factor.value = d.factor; f.factors.value = d.factors; } });
    var formMsg = h('div', {});
    var saveBtn = h('button', { type: 'button', class: 'ins-btn' }, ['Save scenario']);
    var newBtn = h('button', { type: 'button', class: 'ins-btn ghost' }, ['New']);
    function fill(s) {
      f.id.value = s ? s.id : ''; f.name.value = s ? s.name : ''; f.kind.value = s ? s.kind : 'custom'; f.factor.value = s ? s.factor : 100;
      f.factors.value = s ? s.factors : ''; f.cycles.value = s ? s.cycles : 4; f.base.value = s ? s.base : 0; f.rule.value = s ? s.rule : 'PROPORTIONAL';
      f.efficiency.value = s ? s.efficiency : 100; f.minRelease.value = s ? s.minRelease : 0; f.tailBoost.value = s ? s.tailBoost : 0; f.notes.value = s ? s.notes : '';
    }
    newBtn.addEventListener('click', function () { fill(null); clear(formMsg); });
    saveBtn.addEventListener('click', function () {
      var p = {}; Object.keys(f).forEach(function (k) { p[k] = f[k].value; });
      api('scenario/save', p, true).then(function () { clear(formMsg).appendChild(msg('Saved.', 'good')); fill(null); load(); }).catch(function (e) { fail(e, formMsg); });
    });
    form.body.appendChild(h('div', { class: 'ins-row' }, [field('Name', f.name, true), field('Type', f.kind), field('Supply, % of normal', f.factor), field('Per-cycle % (overrides)', f.factors), field('Cycles left', f.cycles)]));
    form.body.appendChild(h('div', { class: 'ins-row', style: 'margin-top:10px' }, [field('Normal water per cycle (MCM)', f.base), field('Allocation rule', f.rule), field('Delivery efficiency %', f.efficiency), field('Minimum per WUA (MCM)', f.minRelease), field('Tail-end boost', f.tailBoost), field('Notes', f.notes, true)]));
    form.body.appendChild(h('div', { class: 'ins-row', style: 'margin-top:12px' }, [saveBtn, newBtn]));
    form.body.appendChild(f.id); form.body.appendChild(formMsg);

    var selA = select([], ''), selB = select([], '');
    function run(s) {
      clear(resBox).appendChild(h('p', { class: 'ins-muted', text: 'Running...' }));
      api('scenario/run', Object.assign(seasonParams(), { id: s.id }), false).then(function (r) {
        var box = h('div', {});
        resBox.replaceChild(box, resBox.firstChild);
        box.appendChild(h('h3', { text: s.name + ' · ' + season + ' ' + year }));
        var inner = h('div', {}); box.appendChild(inner); resultView(r, inner);
        box.appendChild(h('div', { class: 'ins-row', style: 'margin-top:10px' }, [download('scenario', Object.assign(seasonParams(), { id: s.id }), 'Download CSV')]));
      }).catch(function (e) { fail(e, resBox); });
    }
    function load() {
      api('scenarios').then(function (l) {
        clear(listBox);
        listBox.appendChild(table([{ h: 'Name' }, { h: 'Type' }, { h: 'Supply', num: true }, { h: 'Cycles', num: true }, { h: 'Rule' }, { h: '' }], l.map(function (s) {
          return h('tr', {}, [td(s.name), td(s.kind), td(s.factors ? s.factors + ' %' : f1(s.factor) + ' %', true), td(s.cycles, true), td(s.rule),
            td(h('div', { class: 'ins-row' }, [
              h('button', { type: 'button', class: 'ins-btn small', onclick: function () { run(s); } }, ['Run']),
              h('button', { type: 'button', class: 'ins-btn small ghost', onclick: function () { fill(s); window.scrollTo(0, form.el.offsetTop - 80); } }, ['Edit']),
              h('button', { type: 'button', class: 'ins-btn small danger', onclick: function () {
                if (confirm('Delete the scenario "' + s.name + '"?')) { api('scenario/delete', { id: s.id }, true).then(load).catch(function (e) { fail(e, listBox); }); } } }, ['Delete'])]))]);
        })));
        [selA, selB].forEach(function (sel, i) { clear(sel); l.forEach(function (s, k) { var o = h('option', { value: s.id }, [s.name]); if (k === Math.min(i, l.length - 1)) { o.setAttribute('selected', ''); } sel.appendChild(o); }); });
      }).catch(function (e) { fail(e, listBox); });
    }
    var cmpBtn = h('button', { type: 'button', class: 'ins-btn' }, ['Compare']);
    cmpBtn.addEventListener('click', function () {
      clear(cmpBox).appendChild(h('p', { class: 'ins-muted', text: 'Comparing...' }));
      api('scenario/compare', Object.assign(seasonParams(), { a: selA.value, b: selB.value }), false).then(function (d) {
        clear(cmpBox);
        cmpBox.appendChild(h('div', { class: 'ins-grid2' }, [0, 1].map(function (i) {
          var r = i ? d.b : d.a;
          return h('div', { class: 'ins-card' }, [h('h2', { text: (i ? 'B: ' : 'A: ') + r.scenario.name }), h('div', { class: 'ins-stats' }, [
            stat('Delivered', f1(r.overallPct) + ' %'), stat('Unmet', f3(r.totalRemaining) + ' MCM'), stat('Lowest WUA', f1(r.minPct) + ' %'), stat('Fairness', Number(r.jain).toFixed(3))])]);
        })));
        var rows = d.a.wuas.map(function (w, i) {
          var wb = d.b.wuas[i], diff = wb.pct - w.pct;
          return h('tr', {}, [td(w.name + ' (' + w.code + ')'), td(h('div', {}, [f1(w.pct) + ' %', bar(w.pct)])), td(h('div', {}, [f1(wb.pct) + ' %', bar(wb.pct, 'b')])),
            td((diff > 0 ? '+' : '') + f1(diff) + ' points', true)]);
        });
        cmpBox.appendChild(table([{ h: 'WUA' }, { h: 'A: % fulfilled' }, { h: 'B: % fulfilled' }, { h: 'B minus A', num: true }], rows));
      }).catch(function (e) { fail(e, cmpBox); });
    });
    cmp.body.insertBefore(h('div', { class: 'ins-row' }, [field('Scenario A', selA), field('Scenario B', selB), cmpBtn]), cmpBox);
    [list, result, form, cmp].forEach(function (x) { root.appendChild(x.el); });
    load();
  }

  // ---------------------------------------------------------------- 4. allocation rules (optimiser)
  function optimiserTab(root) {
    if (!season) { root.appendChild(msg('Create a release cycle first.')); return; }
    var c = card('Compare allocation rules', 'Shows how the water of one cycle would be shared by each rule, and how fair the result is. Nothing changes until you press "Use this rule" on a Draft cycle.');
    var cycleSel = select([['', 'Whole season (planning only)']], '');
    var water = h('input', { type: 'number', min: '0', step: '0.001', placeholder: 'only for the whole season' });
    var minRel = h('input', { type: 'number', min: '0', step: '0.001', value: '0' }), tail = h('input', { type: 'number', min: '0', step: '0.1', value: '0.5' });
    var out = h('div', {}), go = h('button', { type: 'button', class: 'ins-btn' }, ['Compare rules']);
    c.body.appendChild(h('div', { class: 'ins-row' }, [field('Release cycle', cycleSel), field('Water (MCM)', water), field('Minimum per WUA (MCM)', minRel), field('Tail-end boost', tail), go]));
    c.body.appendChild(h('p', { class: 'ins-muted', text: 'Fairest = raises the lowest "% of approved water fulfilled" first. Tail-end boost 0.5 means the last WUA of the canal aims for 50 % higher fulfilment than the first. Set where each WUA sits below.' }));
    c.body.appendChild(out);
    root.appendChild(c.el);
    api('cycles', seasonParams()).then(function (l) {
      l.forEach(function (x) { cycleSel.appendChild(h('option', { value: x.id }, ['Cycle ' + x.no + ' · ' + x.status + ' · ' + f3(x.available) + ' MCM'])); });
    }).catch(function () { /* the list stays with the season-wide choice */ });

    go.addEventListener('click', function () {
      clear(out).appendChild(h('p', { class: 'ins-muted', text: 'Calculating...' }));
      api('optimise', Object.assign(seasonParams(), { cycleId: cycleSel.value, water: water.value, minRelease: minRel.value, tailBoost: tail.value }), false).then(function (d) {
        clear(out);
        out.appendChild(h('p', { class: 'ins-muted', text: (d.cycle ? d.cycle + ' · ' : '') + 'Water to share: ' + f3(d.water) + ' MCM · WUAs taking part: ' + d.wuas.length }));
        if (!d.wuas.length) { out.appendChild(msg('No WUA is selected for this cycle, or none has water left to receive.')); return; }
        var cols = [{ h: 'WUA' }, { h: 'Remaining', num: true }, { h: 'Position', num: true }];
        if (d.cycle) { cols.push({ h: 'Final now', num: true }); }
        d.rules.forEach(function (r) { cols.push({ h: r.id === 'PROPORTIONAL' ? 'Proportional (now)' : r.label.split(':')[0], num: true }); });
        var rows = d.wuas.map(function (w) {
          var cells = [td(w.name + ' (' + w.code + ')'), td(f3(w.remaining), true), td(f1(w.position), true)];
          if (d.cycle) { cells.push(td(f3(d.current[w.code]), true)); }
          d.rules.forEach(function (r) { cells.push(td(f3(r.release[w.code]) + '  (' + f1(r.pctAfter[w.code]) + ' %)', true)); });
          return h('tr', {}, cells);
        });
        var fair = ['Lowest WUA after (%)', 'Fairness index'], base = d.cycle ? 4 : 3;
        [['minPct', fair[0], f1], ['jain', fair[1], function (v) { return Number(v).toFixed(3); }]].forEach(function (m) {
          var cells = [td(m[1]), td(''), td('')]; if (d.cycle) { cells.push(td('')); }
          d.rules.forEach(function (r) { cells.push(td(m[2](r[m[0]]), true)); });
          rows.push(h('tr', { class: 'total' }, cells));
        });
        var apply = [td('Use this rule'), td(''), td('')]; if (d.cycle) { apply.push(td('')); }
        d.rules.forEach(function (r) {
          apply.push(td(d.draft ? h('button', { type: 'button', class: 'ins-btn small', onclick: function () {
            if (!confirm('Set the Final scheduled quantities of this cycle with the rule "' + r.label + '"?')) { return; }
            api('optimise/apply', { cycleId: cycleSel.value, rule: r.id, minRelease: minRel.value, tailBoost: tail.value }, true).then(function (a) { out.insertBefore(msg(a.message, 'good'), out.firstChild); }).catch(function (e) { out.insertBefore(msg(e.message, 'error'), out.firstChild); });
          } }, ['Use']) : h('span', { class: 'ins-muted', text: d.cycle ? 'Not a Draft' : '' }), true));
        });
        rows.push(h('tr', {}, apply));
        out.appendChild(table(cols, rows));
        out.appendChild(h('p', { class: 'ins-muted', text: 'Each cell: MCM released in this cycle (and the % of the approved quantity the WUA has received afterwards). "Use" fills the Final scheduled column of a Draft cycle; the normal checks of the cycle still apply and you can still edit it.' }));
      }).catch(function (e) { fail(e, out); });
    });

    var pc = card('Where each WUA sits on the canal system', '0 = head end, 1 = tail end. Used only by the "Protect tail-end WUAs" rule. Leave 0 if you do not want to use it.');
    var pbox = h('div', {}); pc.body.appendChild(pbox); root.appendChild(pc.el);
    api('optimise', Object.assign(seasonParams(), { water: 0 })).then(function (d) {
      pbox.appendChild(table([{ h: 'WUA' }, { h: 'Position (0 to 1)' }, { h: '' }], d.wuas.map(function (w) {
        var inp = h('input', { type: 'number', min: '0', max: '1', step: '0.05', value: String(w.position), style: 'width:90px' }), note = h('span', { class: 'ins-muted' });
        var b = h('button', { type: 'button', class: 'ins-btn small ghost', onclick: function () { api('position', { code: w.code, position: inp.value }, true).then(function () { note.textContent = ' saved'; }).catch(function (e) { note.textContent = ' ' + e.message; }); } }, ['Save']);
        return h('tr', {}, [td(w.name + ' (' + w.code + ')'), td(inp), td(h('span', {}, [b, note]))]);
      })));
    }).catch(function (e) { fail(e, pbox); });
  }

  // ---------------------------------------------------------------- 5. risk flags
  function riskTab(root) {
    if (!season) { root.appendChild(msg('Create a release cycle first.')); return; }
    var c = card('Risk flags: who may finish ' + season + ' ' + year + ' short?', 'A WUA is flagged when the water it can still receive before the season ends (its usual release per cycle x the cycles still to come) is less than what it still needs. HIGH = covers under 60 %, MEDIUM = under 90 %.');
    var out = h('div', {}); c.body.appendChild(out); root.appendChild(c.el);
    api('risk', seasonParams()).then(function (d) {
      out.appendChild(h('div', { class: 'ins-stats' }, [stat('Cycles still expected', f1(d.cyclesLeft)), stat('Average cycle water', f3(d.avgCycleWater) + ' MCM'), stat('Season ends', d.seasonEnd || 'not set')]));
      if (!d.rows.length) { out.appendChild(msg('No WUA has an approved quantity in this season yet.')); return; }
      out.appendChild(table([{ h: 'WUA' }, { h: 'Risk' }, { h: 'Approved', num: true }, { h: 'Released', num: true }, { h: 'Remaining', num: true }, { h: 'Can still receive', num: true }, { h: 'Why' }],
        d.rows.map(function (r) { return h('tr', {}, [td(r.name + ' (' + r.code + ')'), td(h('span', { class: 'ins-badge ' + r.level }, [r.level])), td(f3(r.approved), true), td(f3(r.released), true), td(f3(r.remaining), true), td(f3(r.projected), true), td(r.reason)]); })));
      out.appendChild(h('p', { class: 'ins-muted', text: 'The season end dates come from the table season_calendar (assumed: Kharif ends 31 Oct, Rabi ends 31 Mar). Change them in the database if your project uses other dates.' }));
    }).catch(function (e) { fail(e, out); });
  }

  // ---------------------------------------------------------------- 6. reports and audit
  function reportsTab(root) {
    var r = card('Reports', 'Spreadsheet (CSV) files open in Excel. The printable cycle report opens in a new tab: use Print, then "Save as PDF".');
    var cycleSel = select([], '');
    var row1 = h('div', { class: 'ins-row' }, [field('Release cycle', cycleSel),
      h('a', { class: 'ins-btn sc-export-icon sc-export-pdf', title: 'Printable report', 'aria-label': 'Printable report', href: '#', onclick: function (e) { e.preventDefault(); if (cycleSel.value) { window.open(ctx + '/wrd/insights/export?type=cycle&format=html&cycleId=' + encodeURIComponent(cycleSel.value), '_blank'); } } }, []),
      h('a', { class: 'ins-btn sc-export-icon sc-export-csv ghost', title: 'Cycle CSV', 'aria-label': 'Cycle CSV', href: '#', onclick: function (e) { e.preventDefault(); if (cycleSel.value) { window.location = ctx + '/wrd/insights/export?type=cycle&cycleId=' + encodeURIComponent(cycleSel.value); } } }, [])]);
    r.body.appendChild(row1);
    r.body.appendChild(h('div', { class: 'ins-row', style: 'margin-top:12px' }, [season ? download('season', seasonParams(), 'Season summary CSV (' + season + ' ' + year + ')') : null]));
    root.appendChild(r.el);
    if (season) { api('cycles', seasonParams()).then(function (l) { l.forEach(function (x) { cycleSel.appendChild(h('option', { value: x.id }, ['Cycle ' + x.no + ' · ' + x.status + ' · ' + x.start + ' to ' + x.end])); }); }).catch(function () {}); }

    var a = card('Audit log', 'Who changed what and when: every save, approval, release entry and download made through the application. Passwords are never stored.');
    var from = h('input', { type: 'date' }), to = h('input', { type: 'date' }), user = h('input', { type: 'text', placeholder: 'user name' }), q = h('input', { type: 'text', placeholder: 'text in path, action or details' });
    var box = h('div', {}), go = h('button', { type: 'button', class: 'ins-btn' }, ['Show']);
    function params() { return { from: from.value, to: to.value, user: user.value, q: q.value }; }
    function load() {
      clear(box).appendChild(h('p', { class: 'ins-muted', text: 'Loading...' }));
      api('audit', Object.assign(params(), { limit: 200 })).then(function (rows) {
        clear(box);
        if (!rows.length) { box.appendChild(msg('No entries for this filter yet.')); return; }
        box.appendChild(table([{ h: 'Time' }, { h: 'User' }, { h: 'Role' }, { h: 'Action' }, { h: 'Path' }, { h: 'Details' }, { h: 'Status' }],
          rows.map(function (x) { return h('tr', {}, [td(x.at), td(x.user), td(x.role), td(x.action), td(x.method + ' ' + x.path), td(x.details), td(x.status)]); })));
        box.appendChild(h('p', { class: 'ins-muted', text: 'Showing the latest ' + rows.length + ' entries.' }));
      }).catch(function (e) { fail(e, box); });
    }
    go.addEventListener('click', load);
    var dl = h('a', { class: 'ins-btn sc-export-icon sc-export-csv ghost', title: 'Download CSV', 'aria-label': 'Download CSV', href: '#', onclick: function (e) { e.preventDefault(); window.location = ctx + '/wrd/insights/export?' + qs(Object.assign({ type: 'audit' }, params())); } }, []);
    a.body.appendChild(h('div', { class: 'ins-row' }, [field('From', from), field('To', to), field('User', user), field('Contains', q, true), go, dl]));
    a.body.appendChild(box);
    root.appendChild(a.el);
    load();
  }

  // ---------------------------------------------------------------- start
  renderTabs();
  api('meta').then(function (m) {
    meta = m; csrf = m.csrf || csrf;
    if (m.seasonYears && m.seasonYears.length) { season = m.seasonYears[0][0]; year = Number(m.seasonYears[0][1]); }
    renderSeason(); renderBody();
  }).catch(function (e) { fail(e, document.getElementById('insBody')); });
}());
