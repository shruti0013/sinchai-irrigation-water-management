(() => {
  const $ = id => document.getElementById(id);
  const dock = $('mapHistory');
  const search = $('mapHistorySearch');
  const cyclePicker = $('mapHistoryCycle');
  const columns = ['Season', 'Cycle', 'Release dates', 'Planned (MCM)', 'Released (MCM)', 'Status'];
  const routes = new Map();
  const requestColumns = ['Request', 'Season', 'Supply period', 'Crop', 'Requested (MCM)', 'Status'];
  let wua = null, history = [], requests = [], generation = 0, historyMetrics = null;
  const releasesVisible = () => !$('mapHistoryRows').hidden;
  const matchesSearch = row => row.some(value => value.toLowerCase().includes(search.value.trim().toLowerCase()));
  const visibleRows = () => releasesVisible() ? filtered() : requests.filter(matchesSearch);
  const visibleColumns = () => releasesVisible() ? columns : requestColumns;
  const reportTitle = () => releasesVisible() ? 'Water release history' : 'Water requests';
  const text = (value, fallback = '-') => value == null || value === '' ? fallback : String(value);
  const mcm = value => value == null ? '-' : Number(value).toFixed(3);
  const key = value => String(value).replace(/^0+(?=\d)/, '');
  const sameWua = code => wua && key(wua.code) === key(code);
  const metricKey = (code, season, year) => key(code) + '|' + String(season || '').toLowerCase() + '|' + String(year || '');
  function applyHistoryMetrics() {
    if (!wua || !historyMetrics || historyMetrics.key !== metricKey(wua.code, wua.season, wua.seasonYear)) return;
    wua = { ...wua, approved: historyMetrics.approved, cumulative: historyMetrics.cumulative,
      remaining: Math.max(0, historyMetrics.approved - historyMetrics.cumulative) };
  }

  function summary() {
    if (!wua) return;
    $('mapHistoryTitle').textContent = wua.name.replace(/\s+(?:Water User Association|WUA)\s*$/i, '') + ' (Code ' + wua.code + ')';
    const facts = [
      ['Village', wua.village], ['Taluka', wua.taluka], ['Command area', wua.area == null ? null : wua.area + ' ha'],
      ['Entitlement', wua.entitlement == null ? null : mcm(wua.entitlement) + ' MCM'],
      ['Approved', wua.approved == null ? null : mcm(wua.approved) + ' MCM'],
      ['Released so far', wua.cumulative == null ? null : mcm(wua.cumulative) + ' MCM'],
      ['Remaining', wua.remaining == null ? null : mcm(wua.remaining) + ' MCM']
    ];
    $('mapHistorySummary').replaceChildren(...facts.slice(3).filter(([, value]) => value != null && value !== '').map(([label, value]) => {
      const field = document.createElement('div');
      const name = document.createElement('span');
      const amount = document.createElement('strong');
      name.textContent = label;
      amount.textContent = value;
      field.append(name, amount);
      return field;
    }));
  }

  function showRecords(releases) {
    $('mapRequestsView').setAttribute('aria-pressed', String(!releases));
    $('mapReleaseView').setAttribute('aria-pressed', String(releases));
    $('mapRequestRows').hidden = releases;
    $('mapHistoryRows').hidden = !releases;
    $('mapHistoryTools').hidden = false;
    cyclePicker.hidden = !releases;
    search.placeholder = releases ? 'Search in releases' : 'Search water requests';
    renderRows();
    dock.classList.add('map-history-open');
  }
  $('mapRequestsView').addEventListener('click', () => showRecords(false));
  $('mapReleaseView').addEventListener('click', () => showRecords(true));
  window.addEventListener('sinch-map-requests', event => {
    if (!sameWua(event.detail.code)) return;
    requests = event.detail.requests.map(r => [
      text(r.requestCode), text(r.season), text(r.supplyPeriod), text(r.crop),
      mcm(r.waterDemandMcm), text(r.status).replaceAll('_', ' ').toLowerCase()
    ]);
    $('mapHistoryTools').hidden = false;
    renderRows();
    dock.classList.add('map-history-open');
  });

  function filtered() {
    const term = search.value.trim().toLowerCase();
    return history.filter(row => (!cyclePicker.value || cyclePicker.value === row[0] + " · " + row[1]) &&
      row.some(value => value.toLowerCase().includes(term)));
  }
  const dateFormat = new Intl.DateTimeFormat('en-GB', { day:'numeric', month:'short', year:'numeric', timeZone:'UTC' });
  function formatDates(start, end) {
    const a = Date.parse(start), b = Date.parse(end);
    return Number.isFinite(a) && Number.isFinite(b) && a <= b
      ? dateFormat.formatRange(new Date(a), new Date(b)) : text(start);
  }
  function totals(rows) {
    const add = index => rows.reduce((total, row) => total + (Number(row[index]) || 0), 0);
    return ['Total', '', '', '', rows.some(row => row[4] !== '-') ? mcm(add(4)) : '-', ''];
  }
  function table(rows, showTotals = false, headings = columns) {
    const result = document.createElement('table');
    const head = result.createTHead().insertRow();
    headings.forEach(label => {
      const cell = document.createElement('th');
      cell.scope = 'col'; cell.textContent = label; head.append(cell);
    });
    const body = result.createTBody();
    rows.forEach(row => {
      const tr = body.insertRow();
      row.forEach((value, index) => {
        const cell = tr.insertCell();
        cell.textContent = value;
        if (index === 5 && headings === columns) {
          const badge = document.createElement('span');
          badge.textContent = value;
          badge.className = value === 'Released' ? 'history-released' : value === 'Partly released' ? 'history-partial' : value === 'Scheduled' ? 'history-scheduled' : '';
          cell.replaceChildren(badge);
        }
      });
    });
    if (showTotals && rows.length) {
      const footer = result.createTFoot().insertRow();
      totals(rows).forEach(value => { footer.insertCell().textContent = value; });
    }
    return result;
  }
  function renderRows() {
    if (!releasesVisible()) {
      const rows = visibleRows();
      const host = $('mapRequestRows');
      if (rows.length) host.replaceChildren(table(rows, false, requestColumns));
      else host.textContent = search.value ? 'No matching water requests.' : 'No water requests recorded for this WUA.';
      return;
    }
    const rows = filtered();
    const host = $('mapHistoryRows');
    if (rows.length) host.replaceChildren(table(rows, true));
    else host.textContent = 'No matching release records.';
  }
  function clear() {
    generation++;
    requests = []; search.value = '';
    $('mapRequestRows').textContent = 'Select the WUA boundary to view water requests.';
    $('mapHistoryTitle').textContent = '';
    $('mapReleaseView').hidden = true;
    showRecords(false);
    wua = null; history = []; requests = []; historyMetrics = null; search.value = ''; dock.classList.remove("map-history-open"); dock.hidden = true; $('mapHistoryTools').hidden = true;
    $('mapHistoryRows').replaceChildren();
  }
  window.addEventListener('sinch-map-clear', clear);
  window.addEventListener('sinch-map-wua', event => {
    const same = sameWua(event.detail.code);
    if (!same) clear();
    wua = { ...wua, ...event.detail };
    applyHistoryMetrics();
    dock.hidden = false;
    $('mapHistoryTools').hidden = false;
    summary();
  });
  window.addEventListener('sinch-map-route', event => {
    routes.set(key(event.detail.code), event.detail);
  });
  window.addEventListener('sinch-map-history', async event => {
    if (!sameWua(event.detail.code)) return;
    const request = ++generation;
    $('mapReleaseView').hidden = false;
    if (!event.detail.background) showRecords(true);
    $('mapHistoryRows').textContent = 'Loading release history...';
    $('mapHistoryTools').hidden = false;
    try {
      const records = await event.detail.records;
      if (generation !== request) return;
      const actualTotal = records.reduce((total, { entry }) =>
        total + (entry.actual == null ? 0 : (Number(entry.actual) || 0)), 0);
      if (wua) {
        const latest = records.length ? records[records.length - 1] : null;
        const cycle = latest && latest.cycle;
        const approvedValue = latest && latest.entry && (latest.entry.approved ?? latest.entry.accepted);
        const approved = approvedValue != null && Number.isFinite(Number(approvedValue))
          ? Number(approvedValue) : Number(wua.approved || 0);
        const season = cycle ? cycle.season : wua.season;
        const seasonYear = cycle ? cycle.year : wua.seasonYear;
        historyMetrics = { key: metricKey(wua.code, season, seasonYear), approved, cumulative: actualTotal };
        wua = { ...wua, season, seasonYear, approved, cumulative: actualTotal,
          remaining: Math.max(0, approved - actualTotal) };
        summary();
      }
      history = records.map(({ cycle, entry }) => [
        text(cycle.season) + ' ' + text(cycle.year), 'Cycle ' + text(cycle.no),
        formatDates(cycle.start, cycle.end), mcm(entry.final), mcm(entry.actual),
        entry.actual != null ? (Number(entry.actual) > 0 ? (Number(entry.actual) < Number(entry.final) ? 'Partly released' : 'Released') : 'No release') :
          ({SCHEDULE_GENERATED:'Scheduled',CONFIRMED:'Scheduled',DRAFT:'Draft',CLOSED:'Closed'})[cycle.status] || text(cycle.status)
      ]);
      $('mapHistoryTools').hidden = false;
      dock.classList.add('map-history-open');
      search.value = '';
      cyclePicker.replaceChildren(new Option('All cycles', ''));
      for (const cycle of new Set(history.map(row => row[0] + ' · ' + row[1]))) {
        cyclePicker.add(new Option(cycle, cycle));
      }
      renderRows();
    } catch {
      if (generation === request) $('mapHistoryRows').textContent = 'Release history could not be loaded. Try playing the cycle again.';
    }
  });
  $('mapHistoryClose').addEventListener('click', () => {
    clear();
    window.SinchMap?.clearSelection?.();      // the highlight on the map goes away with the panel
  });
  search.addEventListener('input', renderRows);
  cyclePicker.addEventListener('change', renderRows);

  function metadata() {
    const route = routes.get(key(wua.code));
    const generated = new Intl.DateTimeFormat('en-IN', {
      timeZone:'Asia/Kolkata', dateStyle:'medium', timeStyle:'medium'
    }).format(new Date()) + ' IST';
    const canals = route?.canals?.length ? route.canals : route?.names;
    return [
      ['Generated', generated], ['Generated by', document.body.dataset.mapUser],
      ['WUA name', wua.name], ['WUA code', wua.code], ['Dam', text(route?.dam)],
      ...(canals?.length ? [['Canal path from dam to WUA', canals.join(' / ')]] : [])
    ];
  }
  function summaryRows() {
    return Array.from($('mapHistorySummary').children, field =>
      Array.from(field.children, item => item.textContent));
  }
  function csvCell(value) {
    const raw = String(value ?? '');
    const safe = /^\s*[=+@-]/.test(raw) ? "'" + raw : raw;
    return '"' + safe.replace(/"/g, '""') + '"';
  }
  $('mapHistoryCsv').addEventListener('click', () => {
    if (!wua || !visibleRows().length) return;
    const csv = [['SinchAI ' + reportTitle()], ...metadata(), ...summaryRows(), [], visibleColumns(), ...visibleRows()]
      .map(row => row.map(csvCell).join(',')).join('\r\n');
    const url = URL.createObjectURL(new Blob(['\ufeff', csv], { type:'text/csv;charset=utf-8' }));
    const link = document.createElement('a');
    link.href = url; link.download = 'SinchAI-' + reportTitle().toLowerCase().replaceAll(' ', '-') + '.csv'; link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  });
  async function printReport() {
    if (!wua || !visibleRows().length) return;
    const exportingReleases = releasesVisible();
    const exportedTitle = reportTitle();
    const exportedTable = table(visibleRows(), exportingReleases, visibleColumns());
    const report = document.createElement('article');
    report.className = 'map-print-report';
    const caption = document.createElement('h1');
    caption.textContent = 'SinchAI | Water release history';
    const heading = document.createElement('header');
    heading.className = 'map-report-heading';
    const brand = document.createElement('strong');
    brand.textContent = 'SinchAI';
    const project = document.createElement('span');
    project.textContent = 'Gosikhurd National Project';
    heading.append(brand, project);
    report.append(heading, caption);
    caption.textContent = reportTitle() + (releasesVisible() && history[0] ? ' | ' + history[0][0] : '');
    metadata().forEach(([label, value]) => {
      const line = document.createElement('p');
      line.textContent = label + ': ' + value;
      report.append(line);
    });
    const details = $('mapHistorySummary').textContent;
    if (details) {
      const line = document.createElement('p');
      line.textContent = summaryRows().map(([label, value]) => label + ': ' + value).join(' | ');
      report.append(line);
    }
    const route = routes.get(key(wua.code));
    const view = window.SinchMap?.view;
    if (route?.extent && view) {
      const previous = view.viewpoint.clone();
      try {
        window.SinchMap.pauseReleaseForExport?.();
        await view.goTo(route.extent, { animate:false });
        await new Promise(resolve => {
          const until = performance.now() + 5000;
          function ready() {
            if (!view.updating || performance.now() >= until) resolve();
            else requestAnimationFrame(ready);
          }
          requestAnimationFrame(ready);
        });
        const shot = await view.takeScreenshot({ format:'png', width:1000 });
        const image = new Image();
        image.alt = 'Full dam-to-WUA canal route';
        image.src = shot.dataUrl;
        await image.decode();
        report.append(image);
      } catch {
        const notice = document.createElement('p');
        notice.textContent = 'The route map could not be captured.';
        report.append(notice);
      } finally {
        await view.goTo(previous, { animate:false }).catch(() => {});
      }
    }
    const historyTitle = document.createElement('h2');
    historyTitle.textContent = exportedTitle;
    report.append(historyTitle, exportedTable);
    document.body.append(report);
    try { window.print(); } finally { report.remove(); }
  }
  $('mapHistoryPdf').addEventListener('click', printReport);
})();
