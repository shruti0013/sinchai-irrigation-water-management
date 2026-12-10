(() => {
  const view = document.body.dataset.wrdView;
  const create = (tag, text, className) => {
    const element = document.createElement(tag);
    if (text != null) element.textContent = text;
    if (className) element.className = className;
    return element;
  };
  const currentTab = {plan: 0, saved: 0, calendar: 1, charts: 2}[view];
  document.querySelectorAll('.wrd-tabs a')[currentTab]?.setAttribute('aria-current', 'page');

  if (window.parent !== window && ['request-detail', 'saved'].includes(view)) {
    document.documentElement.classList.add('wrd-frame-root');
    document.body.classList.add('wrd-frame');
    if (view === 'request-detail') {
      const main = document.querySelector('main');
      const form = document.querySelector('.allocation-form');
      const optional = Array.from(main.querySelectorAll(':scope > .water-card'))
        .filter(section => !section.matches('.wrd-request-facts,.wrd-request-approval') && !section.contains(form));
      if (optional.length) {
        const history = create('details', null, 'wrd-drawer-history');
        history.append(create('summary', 'History and corrections'), ...optional);
        main.append(history);
      }
      const facts = main.querySelector('.wrd-request-facts');
      if (facts) {
        const details = create('details', null, 'wrd-drawer-history');
        facts.before(details);
        details.append(create('summary', 'Request details'), facts);
      }

    }
  }

  if (view === 'requests') {
    const drawer = document.querySelector('.wrd-drawer');
    const frame = drawer.querySelector('iframe');
    const close = drawer.querySelector('[data-close-request]');
    let selected;
    const show = row => {
      selected?.classList.remove('wrd-selected');
      selected = row;
      selected.classList.add('wrd-selected');
      drawer.querySelector('strong').textContent = row.cells[0].textContent.trim();
      const status = row.querySelector('.status');
      drawer.querySelector('[data-drawer-status]').replaceChildren(...(status ? [status.cloneNode(true)] : []));
      frame.src = row.dataset.href;
      drawer.hidden = false;
    };
    document.querySelector('.requests-table')?.addEventListener('click', event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return;
      const row = event.target.closest('tr[data-href]');
      if (row && !String(window.getSelection())) { event.preventDefault(); show(row); }
    });
    document.querySelector('.requests-table')?.addEventListener('keydown', event => {
      if (!event.target.matches('tr[data-href]') || !['Enter',' '].includes(event.key)) return;
      event.preventDefault();
      show(event.target);
      close.focus();
    });
    close.addEventListener('click', () => {
      drawer.hidden = true;
      frame.removeAttribute('src');
      selected?.classList.remove('wrd-selected');
      selected?.focus();
      selected = null;
    });
    const first = document.querySelector('.requests-table tr[data-href]:has(.status-pending):not(.portal-page-off)')
      || document.querySelector('.requests-table tr[data-href]');
    if (first && matchMedia('(min-width: 1050px)').matches) show(first);
    frame.addEventListener('load', () => {
      const child = frame.contentDocument;
      if (!child) return;
      child.querySelector('.back-link')?.addEventListener('click', event => {
        event.preventDefault();
        location.reload();
      });
      if (child.querySelector('.success-message')) {
        fetch(location.href, { credentials: 'same-origin', cache: 'no-store' }).then(response => response.text()).then(html => {
          const fresh = new DOMParser().parseFromString(html, 'text/html');
          const matching = Array.from(fresh.querySelectorAll('.requests-table tr[data-href]'))
            .find(row => row.dataset.href === selected?.dataset.href);
          if (matching && selected) {
            for (const index of [selected.cells.length - 2, ...Array.from(selected.cells).map((cell, i) => cell.hasAttribute('data-approved-cell') ? i : -1).filter(i => i >= 0)]) {
              selected.cells[index].replaceChildren(...Array.from(matching.cells[index].childNodes).map(node => document.importNode(node, true)));
            }
            const status = selected.querySelector('.status');
            if (status) drawer.querySelector('[data-drawer-status]').replaceChildren(status.cloneNode(true));
            document.dispatchEvent(new Event('wrd-records-updated'));
          }
        }).catch(() => {});
      }
    });
  }

  if (view === 'saved') {
    const panels = Array.from(document.querySelectorAll('[data-saved-panel]'));
    const activate = key => {
      panels.forEach(panel => { panel.hidden = panel.dataset.savedPanel !== key; });
      document.querySelectorAll('[data-saved-target]').forEach(button => {
        button.setAttribute('aria-pressed', String(button.dataset.savedTarget === key));
      });
    };
    document.querySelectorAll('[data-saved-tabs]').forEach(tabs => {
      panels.forEach(panel => {
        const key = panel.dataset.savedPanel;
        const button = create('button', key === 'all' ? 'All cycles' : 'WUA-wise tracking');
        button.type = 'button';
        button.dataset.savedTarget = key;
        button.addEventListener('click', () => {
          activate(key);
          document.querySelector('[data-saved-panel="' + key + '"] [aria-pressed="true"]')?.focus();
        });
        tabs.append(button);
      });
    });
    activate(new URLSearchParams(location.search).has('s') && panels.length > 1 ? 'tracking' : 'all');
  }

  if (view === 'saved' && window.parent !== window) {
    document.addEventListener('click', event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
      const row = event.target.closest('tr[data-href]');
      if (row && !event.target.closest('a,button') && !String(window.getSelection())) {
        event.stopImmediatePropagation();
        window.parent.location.assign(row.dataset.href);
      }
    }, true);
    document.addEventListener('keydown', event => {
      const row = event.target.closest('tr[data-href]');
      if (row === event.target && (event.key === 'Enter' || event.key === ' ')) {
        event.preventDefault();
        event.stopImmediatePropagation();
        window.parent.location.assign(row.dataset.href);
      }
    }, true);
  }

  function readTable(table) {
    return Array.from(table.rows).filter(row =>
      !row.hidden && row.style.display !== 'none' && row.dataset.wrdMatches !== '0' &&
      (!row.closest('tbody') || row.cells.length > 1)
    ).map(row => Array.from(row.cells)
      .filter(cell => !cell.hasAttribute('data-no-export') && !cell.querySelector('.wrd-sr') && !cell.classList.contains('wrd-filter-only'))
      .map(cell => cell.querySelector('input')?.value ?? cell.textContent.trim().replace(/\s+/g, ' ')));
  }

  function printRows(title, rows) {
    const sheet = create('section', null, 'wrd-print-sheet');
    if (view === 'plan') sheet.dataset.report = 'season-plan';
    const masthead = create('header', null, 'wrd-report-header');
    masthead.append(create('strong', 'SinchAI'), create('p', 'Gosikhurd National Project'));
    const when = new Intl.DateTimeFormat('en-IN', {
      dateStyle: 'long', timeStyle: 'short', timeZone: 'Asia/Kolkata'
    }).format(new Date());
    sheet.append(masthead, create('h1', view === 'requests' ? 'Water Requests Report' : title),
      create('p', 'Generated ' + when + ' IST', 'wrd-report-date'));
    if (view === 'requests') {
      const fields = [
        ['WUA', 'WUAs', 'WUA'],
        ['Season', 'Seasons', 'Season'],
        ['Supply period', 'Supply periods', 'Supply period'],
        ['Status', 'Statuses', 'Status']
      ];
      const metadata = create('dl', null, 'wrd-report-metadata');
      const filters = Array.from(document.querySelectorAll('.wrd-request-filters select'));
      for (const [label, plural, column] of fields) {
        const filter = filters.find(select => select.getAttribute('aria-label') === label);
        const index = rows[0]?.indexOf(column) ?? -1;
        const values = [...new Set(rows.slice(1).map(row => row[index]).filter(Boolean))];
        metadata.append(create('dt', label), create('dd', filter?.value ||
          (label === "WUA" || values.length <= 6 ? values.join(', ') : values.length + ' ' + plural) || 'No matching records'));
      }
      const search = document.querySelector('.wrd-request-filters input')?.value.trim();
      if (search) metadata.append(create('dt', 'Search'), create('dd', search));
      metadata.append(create('dt', 'Requests'), create('dd', String(Math.max(0, rows.length - 1))));
      sheet.append(metadata);
    }
    const table = create('table');
    const head = table.createTHead();
    const body = table.createTBody();
    rows.forEach((values, index) => {
      const row = (index ? body : head).insertRow();
      values.forEach(value => row.append(create(index ? 'td' : 'th', value)));
    });
    sheet.append(table);
    document.body.append(sheet);
    document.body.dataset.wrdPrinting = '';
    const cleanup = () => { sheet.remove(); delete document.body.dataset.wrdPrinting; };
    window.addEventListener('afterprint', cleanup, { once: true });
    window.print();
  }

  document.querySelectorAll('[data-wrd-export]').forEach(group => {
    const table = document.querySelector(group.dataset.wrdExport);
    if (!table) return;
    const title = group.closest('.wrd-card-title')?.querySelector('h2,strong')?.textContent.trim() ||
      document.querySelector('main h1')?.textContent.trim() || 'Release records';
    [['pdf','PDF','Print or save as PDF'], ['csv','CSV','Download CSV']].forEach(([mode, label, description]) => {
      const button = create('button', null, 'sc-export-icon sc-export-' + mode);
      button.type = 'button';
      button.dataset.exportMode = mode;
      button.title = description;
      button.setAttribute('aria-label', description);
      group.append(button);
      button.addEventListener('click', () => {
        const rows = readTable(table);
        if (mode !== 'csv') { printRows(title, rows); return; }
        const csv = rows.map(row => row.map(value => {
          const safe = /^[\s]*[=+\-@]/.test(value) && !/^-\d+(\.\d+)?$/.test(value) ? "'" + value : value;
          return '"' + safe.replace(/"/g, '""') + '"';
        }).join(',')).join('\r\n');
        const url = URL.createObjectURL(new Blob(['\uFEFF', csv], {type: 'text/csv;charset=utf-8'}));
        const link = create('a');
        link.href = url;
        link.download = title.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/-$/, '') + '.csv';
        document.body.append(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
      });
    });
  });

  if (view === 'charts') {
    const weekly = document.getElementById('wrdWeekly');
    if (!weekly) return;
    const { cycles, wuas } = JSON.parse(document.getElementById('rcData').textContent);
    const format = number => Number(number).toFixed(3);
    const approved = wuas.reduce((sum, wua) => sum + wua.approved, 0);
    const released = wuas.reduce((sum, wua) => sum + wua.actual, 0);
    const fulfilled = wuas.filter(wua => wua.state === 'fulfilled').length;
    const counts = document.getElementById('rcCounts');
    counts.replaceChildren();
    const unmet = wuas.reduce((sum, wua) => sum + Math.max(0, Number(wua.remaining) || 0), 0);
    [['Approved demand', format(approved) + ' MCM'], ['Released in closed cycles', format(released) + ' MCM'],
     ['Current unmet demand', format(unmet) + ' MCM'],
     ['WUAs fulfilled', fulfilled + ' of ' + wuas.length]].forEach(([label, value]) => {
      const card = create('div', null, 'rc-count');
      card.append(create('div', label, 'rc-lbl'), create('strong', value, 'rc-num'));
      counts.append(card);
    });
    function drawBars(host, series) {
      host.replaceChildren();
      const legend = create('div', null, 'wrd-week-legend');
      series.forEach(item => {
        const label = create('span', item.label);
        label.style.setProperty('--series', item.color);
        legend.append(label);
      });
      host.append(legend);
      const bars = create('div', null, 'wrd-week-bars');
      const max = Math.max(1, ...cycles.flatMap(cycle => series.map(item => cycle[item.key] || 0)));
      cycles.forEach(cycle => {
        const column = create('div', null, 'wrd-week');
        const pair = create('div', null, 'wrd-week-pair');
        const values = series.map(item => item.label + ' ' +
          (cycle[item.key] == null ? 'pending' : format(cycle[item.key]) + ' MCM'));
        column.title = 'Cycle ' + cycle.no + ' | ' + values.join(' | ');
        column.tabIndex = 0;
        column.setAttribute('aria-label', column.title);
        series.forEach(item => {
          const bar = create('span');
          bar.style.height = ((cycle[item.key] || 0) / max * 100) + '%';
          bar.style.background = item.color;
          pair.append(bar);
        });
        column.append(pair, create('span', 'C' + cycle.no));
        bars.append(column);
      });
      host.append(cycles.length ? bars : create('p', 'No release cycles for this season.'));
    }
    const plannedSeries = {key: 'final', label: 'Planned', color: '#d58b00'};
    const releasedSeries = {key: 'actual', label: 'Released', color: '#00866d'};
    drawBars(weekly, [plannedSeries, releasedSeries]);
    const comparison = document.getElementById('chCycle');
    if (comparison) drawBars(comparison, [
      {key: 'available', label: 'Available', color: '#4377c4'}, plannedSeries, releasedSeries
    ]);
  }
})();
