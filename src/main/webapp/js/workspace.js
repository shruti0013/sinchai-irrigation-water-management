(() => {
  document.querySelectorAll('.workspace-filters form, form.workspace-filters').forEach(form => {
    form.addEventListener('change', event => {
      if (event.target.name === 'date' && form.elements.period.value === 'latest') {
        form.elements.period.value = 'hour';
      }
      form.requestSubmit();
    });
  });

  const table = document.getElementById('workspaceReadingTable');
  if (!table) return;
  const search = document.getElementById('readingSearch');
  const size = document.getElementById('readingPageSize');
  const toggle = document.getElementById('toggleReadings');
  const panel = document.getElementById('readingPanel');
  const previous = document.getElementById('previousReadingPage');
  const next = document.getElementById('nextReadingPage');
  const status = document.getElementById('readingPageStatus');
  const rows = Array.from(table.tBodies[0].rows).filter(row => row.cells.length > 1);
  const wrap = table.closest('.ent-tablewrap');
  const fit = matchMedia('(min-width: 970px) and (min-height: 510px)');
  let page = 0;
  let perPage = Number(size.value);
  function fitPage() {
    if (panel.hidden) return;
    const anchor = page * perPage;
    const head = table.tHead.getBoundingClientRect().height;
    const rowHeight = rows.find(row => !row.hidden)?.getBoundingClientRect().height || 22;
    const capacity = Math.max(1, Math.floor((wrap.clientHeight - head - 2) / rowHeight));
    const selected = Number(size.value);
    perPage = fit.matches ? Math.min(selected, capacity) : selected;
    page = Math.floor(anchor / perPage);
    draw();
  }
  function draw() {
    const text = search.value.trim().toLowerCase();
    const matching = rows.filter(row => row.textContent.toLowerCase().includes(text));
    page = Math.min(page, Math.max(0, Math.ceil(matching.length / perPage) - 1));
    const start = page * perPage;
    const visible = new Set(matching.slice(start, start + perPage));
    rows.forEach(row => { row.hidden = !visible.has(row); });
    status.textContent = matching.length
      ? (start + 1) + '–' + Math.min(start + perPage, matching.length) + ' / ' + matching.length
      : '0 / 0';
    previous.disabled = page === 0;
    next.disabled = start + perPage >= matching.length;
  }
  search.addEventListener('input', () => { page = 0; draw(); });
  size.addEventListener('change', () => { page = 0; fitPage(); });
  previous.addEventListener('click', () => { page--; draw(); });
  next.addEventListener('click', () => { page++; draw(); });
  toggle.addEventListener('click', () => {
    panel.hidden = !panel.hidden;
    toggle.setAttribute('aria-expanded', String(!panel.hidden));
    toggle.textContent = panel.hidden ? 'Show readings' : 'Hide readings';
    if (!panel.hidden) fitPage();
  });
  draw();
  new ResizeObserver(fitPage).observe(wrap);
})();
