(() => {
  const reportLanguage = () => window.sinchaiLanguage?.language?.() || 'en';
  const reportText = value => window.sinchaiLanguage?.translateText?.(String(value), reportLanguage()) || String(value);
  const reportLocale = () => ({ en: 'en-IN', hi: 'hi-IN', mr: 'mr-IN' }[reportLanguage()] || 'en-IN');
  const header = document.querySelector('.site-header');
  const nav = header?.querySelector('.site-nav');
  if (nav?.querySelector('a.nav-link')) {
    const mobile = matchMedia('(max-width: 900px)');
    const menu = document.createElement('button');
    menu.type = 'button';
    menu.className = 'portal-menu';
    const icon = path => '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="' + path + '"/></svg>';
    menu.innerHTML = icon('M4 7h16M4 12h16M4 17h10');
    nav.classList.add('portal-nav');
    nav.id = 'portal-navigation';
    nav.setAttribute('aria-label', 'Module navigation');
    menu.setAttribute('aria-controls', nav.id);
    header.prepend(menu);

    const scrim = document.createElement('div');
    scrim.className = 'portal-scrim';
    scrim.setAttribute('aria-hidden', 'true');
    header.after(scrim);
    document.body.classList.add('portal-has-nav');

    const wrdLinks = ['/dashboard.jsp', '/map.jsp', '/wrd/requests', '/wrd/entitlements', '/wrd/releases'];
    if (nav.querySelector('a[href$="/wrd/releases"]')) {
      nav.querySelectorAll('a.nav-link').forEach(link => {
        if (!wrdLinks.some(path => link.pathname.endsWith(path))) link.remove();
      });
    }
    const links = Array.from(nav.querySelectorAll('a.nav-link'));
    const symbols = {
      Workspace: 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
      Map: 'M3 6l6-3 6 3 6-3v15l-6 3-6-3-6 3zM9 3v15M15 6v15',
      'Water Requests': 'M12 3c3 4 6 7 6 11a6 6 0 0 1-12 0c0-4 3-7 6-11z',
      'Water Entitlement': 'm3 8 9-5 9 5-9 5zM3 13l9 5 9-5M3 17l9 5 9-5',
      'Release Cycles': 'M4 5h16v16H4zM4 10h16M8 3v4M16 3v4',
      'Water Release': 'M4 5h16v16H4zM4 10h16M8 3v4M16 3v4',
      Overview: 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
      Users: 'M4 21v-3a6 6 0 0 1 12 0v3M10 13a4 4 0 1 0 0-8 4 4 0 0 0 0 8'
    };
    const translations = {
      "Workspace": [
        "\u0915\u093e\u0930\u094d\u092f\u0938\u094d\u0925\u0932",
        "\u0915\u093e\u0930\u094d\u092f\u0915\u094d\u0937\u0947\u0924\u094d\u0930"
      ],
      "Map": [
        "\u092e\u093e\u0928\u091a\u093f\u0924\u094d\u0930",
        "\u0928\u0915\u093e\u0936\u093e"
      ],
      "Water Requests": [
        "\u091c\u0932 \u0905\u0928\u0941\u0930\u094b\u0927",
        "\u092a\u093e\u0923\u0940 \u092e\u093e\u0917\u0923\u0940"
      ],
      "Water Entitlement": [
        "\u091c\u0932 \u0939\u0915\u0926\u093e\u0930\u0940",
        "\u092a\u093e\u0923\u0940 \u0939\u0915\u094d\u0915"
      ],
      "Release Cycles": [
        "\u091c\u0932 \u0935\u093f\u0924\u0930\u0923 \u091a\u0915\u094d\u0930",
        "\u092a\u093e\u0923\u0940 \u0938\u094b\u0921\u0923\u094d\u092f\u093e\u091a\u0947 \u0906\u0935\u0930\u094d\u0924\u0928"
      ],
      "Water Release": [
        "\u091c\u0932 \u0935\u093f\u0924\u0930\u0923",
        "\u092a\u093e\u0923\u0940 \u0935\u093f\u0924\u0930\u0923"
      ],
      "Admin Console": [
        "\u092a\u094d\u0930\u0936\u093e\u0938\u0928",
        "\u092a\u094d\u0930\u0936\u093e\u0938\u0928"
      ],
      "Overview": [
        "\u0905\u0935\u0932\u094b\u0915\u0928",
        "\u0906\u0922\u093e\u0935\u093e"
      ],
      "Users": [
        "\u0909\u092a\u092f\u094b\u0917\u0915\u0930\u094d\u0924\u093e",
        "\u0935\u093e\u092a\u0930\u0915\u0930\u094d\u0924\u0947"
      ],
      "Scenario Analysis": [
        "\u092a\u0930\u093f\u0926\u0943\u0936\u094d\u092f \u0935\u093f\u0936\u094d\u0932\u0947\u0937\u0923",
        "\u092a\u0930\u093f\u0938\u094d\u0925\u093f\u0924\u0940 \u0935\u093f\u0936\u094d\u0932\u0947\u0937\u0923"
      ],
      "Last updated": [
        "\u0905\u0902\u0924\u093f\u092e \u0905\u0926\u094d\u092f\u0924\u0928",
        "\u0936\u0947\u0935\u091f\u091a\u0947 \u0905\u0926\u094d\u092f\u0924\u0928"
      ],
      "Reservoir level": [
        "\u091c\u0932\u093e\u0936\u092f \u0938\u094d\u0924\u0930",
        "\u091c\u0932\u093e\u0936\u092f \u092a\u093e\u0924\u0933\u0940"
      ],
      "Live storage": [
        "\u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930\u0923",
        "\u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e"
      ],
      "Gross storage": [
        "\u0915\u0941\u0932 \u092d\u0902\u0921\u093e\u0930\u0923",
        "\u090f\u0915\u0942\u0923 \u0938\u093e\u0920\u093e"
      ],
      "Live storage %": [
        "\u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930\u0923 %",
        "\u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e %"
      ],
      "Gross storage %": [
        "\u0915\u0941\u0932 \u092d\u0902\u0921\u093e\u0930\u0923 %",
        "\u090f\u0915\u0942\u0923 \u0938\u093e\u0920\u093e %"
      ],
      "Storage trend": [
        "\u092d\u0902\u0921\u093e\u0930\u0923 \u0915\u093e \u0930\u0941\u091d\u093e\u0928",
        "\u0938\u093e\u0920\u094d\u092f\u093e\u091a\u093e \u0915\u0932"
      ],
      "Previous year vs this year": [
        "\u092a\u093f\u091b\u0932\u093e \u0935\u0930\u094d\u0937 \u0914\u0930 \u0907\u0938 \u0935\u0930\u094d\u0937",
        "\u092e\u093e\u0917\u0940\u0932 \u0935\u0930\u094d\u0937 \u0935 \u091a\u093e\u0932\u0942 \u0935\u0930\u094d\u0937"
      ],
      "Change": [
        "\u092c\u0926\u0932\u093e\u0935",
        "\u092c\u0926\u0932"
      ],
      "This year live storage": [
        "\u0907\u0938 \u0935\u0930\u094d\u0937 \u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930\u0923",
        "\u091a\u093e\u0932\u0942 \u0935\u0930\u094d\u0937\u093e\u091a\u093e \u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e"
      ],
      "Previous-year live storage": [
        "\u092a\u093f\u091b\u0932\u0947 \u0935\u0930\u094d\u0937 \u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930\u0923",
        "\u092e\u093e\u0917\u0940\u0932 \u0935\u0930\u094d\u0937\u093e\u091a\u093e \u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e"
      ],
      "Previous-year live %": [
        "\u092a\u093f\u091b\u0932\u0947 \u0935\u0930\u094d\u0937 \u0909\u092a\u092f\u094b\u0917\u0940 %",
        "\u092e\u093e\u0917\u0940\u0932 \u0935\u0930\u094d\u0937\u093e\u091a\u093e \u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e %"
      ]
    };
    const labelNodes = [];
    for (const link of links) {
      const label = link.textContent.trim();
      const span = document.createElement('span');
      span.textContent = label;
      link.innerHTML = icon(symbols[label] || 'M5 3h14v18H5zM8 8h8M8 12h8M8 16h5');
      link.append(span);
      labelNodes.push([span, label]);
    }
    document.querySelectorAll('.workspace h1,.workspace-kpis span,.workspace-filters h2,.workspace-comparison h2,.workspace-comparison dt').forEach(element => {
      labelNodes.push([element, element.textContent.trim()]);
    });
    const theme = header.querySelector('[data-theme-toggle]');
    const actions = header.querySelector('.header-actions');
    if (theme && actions) {
      const language = document.createElement('div');
      language.className = 'portal-language';
      language.setAttribute('role', 'group');
      language.setAttribute('aria-label', 'Workspace and navigation language');
      const languages = [['en', 'English'], ['hi', '\u0939\u093f\u0928\u094d\u0926\u0940'], ['mr', '\u092e\u0930\u093e\u0920\u0940']];
      let selected = 'en';
      try { selected = localStorage.getItem('sinchai-shell-language') || 'en'; } catch {}
      languages.forEach(([code, caption]) => {
        const button = document.createElement('button');
        button.type = 'button';
        button.lang = code;
        button.textContent = caption;
        button.addEventListener('click', () => {
          selected = code;
          try { localStorage.setItem('sinchai-shell-language', code); } catch {}
          translate();
        });
        language.append(button);
      });
      function translate() {
        const index = selected === 'hi' ? 0 : selected === 'mr' ? 1 : -1;
        for (const [element, label] of labelNodes) {
          element.textContent = translations[label]?.[index] || label;
          element.lang = translations[label]?.[index] ? selected : 'en';
          if (element.parentElement.matches('.nav-link')) element.parentElement.title = element.textContent;
        }
        Array.from(language.children).forEach(button => button.setAttribute('aria-pressed', String(button.lang === selected)));
      }
      translate();
      theme.before(language);
      theme.innerHTML = '<span class="portal-theme-sun" aria-hidden="true">\u263c</span><span class="portal-theme-track" aria-hidden="true"></span><span class="portal-theme-moon" aria-hidden="true">\u263e</span>';
    }
    const logout = header.querySelector('a[href$="/logout"]');
    if (logout) {
      logout.classList.add('portal-logout');
      logout.setAttribute('aria-label', 'Sign out');
      logout.title = 'Sign out';
      logout.innerHTML = icon('M10 5H4v14h6M9 12h12m-5-5 5 5-5 5');
    }
    const currentPath = location.pathname;
    const active = links.find(link => link.pathname === currentPath || (currentPath.endsWith('/wrd/dam') && link.pathname.endsWith('/dashboard.jsp')))
      || links.find(link => currentPath.startsWith(link.pathname + '/'))
      || (currentPath.endsWith('/wrd/season-schedule') || currentPath.endsWith('/wrd/release-cycle') || currentPath.endsWith('/wrd/calendar') || currentPath.endsWith('/wrd/release-charts') ? links.find(link => link.pathname.endsWith('/wrd/releases')) : null)
      || nav.querySelector('.active');
    active?.setAttribute('aria-current', 'page');

    let expanded = false;
    try { expanded = sessionStorage.getItem('sinchai-nav-expanded') === 'true'; } catch {}
    function show(open, restoreFocus = false) {
      if (restoreFocus) menu.focus();
      nav.hidden = mobile.matches && !open;
      scrim.hidden = !mobile.matches || !open;
      menu.setAttribute('aria-expanded', String(open));
      menu.setAttribute('aria-label', open ? 'Collapse navigation' : 'Expand navigation');
      document.body.classList.toggle('portal-nav-closed', nav.hidden);
      document.body.classList.toggle('portal-icon-rail', !mobile.matches && !open);
    }
    show(!mobile.matches && expanded);
    menu.addEventListener('click', () => {
      const open = menu.getAttribute('aria-expanded') !== 'true';
      if (!mobile.matches) {
        expanded = open;
        try { sessionStorage.setItem('sinchai-nav-expanded', String(open)); } catch {}
      }
      show(open);
    });
    scrim.addEventListener('click', () => show(false, true));
    nav.addEventListener('click', event => {
      if (mobile.matches && event.target.closest('a')) show(false);
    });
    document.addEventListener('keydown', event => {
      if (event.key === 'Escape' && menu.getAttribute('aria-expanded') === 'true') show(false, true);
    });
    mobile.addEventListener('change', () => show(!mobile.matches && expanded));
    const headerSize = new ResizeObserver(() => {
      document.documentElement.style.setProperty('--portal-header', header.offsetHeight + 'px');
    });
    headerSize.observe(header);
  }

  const currentYear = new Date().getFullYear();
  function fillYears(select, extraYears = [], maxYear = currentYear) {
    const selected = select.value;
    const placeholder = Array.from(select.options).find(option => option.value === '');
    select.replaceChildren();
    if (placeholder) select.add(placeholder);
    const latestYear = Math.min(Number(maxYear) || currentYear, currentYear);
    for (let year = latestYear; year >= 2000; year--) {
      select.add(new Option(String(year), String(year)));
    }
    select.value = selected && Number(selected) >= 2000 && Number(selected) <= latestYear
      ? selected : (placeholder ? '' : String(latestYear));
  }

  document.querySelectorAll('select#filterYear').forEach(select => fillYears(select));

  document.querySelectorAll('main table[data-portal-records]').forEach((table, index) => {
    const rows = Array.from(table.tBodies).flatMap(body => Array.from(body.rows))
      .filter(row => row.cells.length > 1 && !(table.id === 'wrdTracking' && row.classList.contains('rel-total-row')));
    const headers = Array.from(table.tHead?.rows[0]?.cells || []);
    if ((!rows.length && table.id !== 'wrdTracking') || !headers.length) return;
    table.classList.add('portal-records');
    table.id ||= 'portal-records-' + index;
    const panel = table.closest('section') || table.parentElement;
    const wrapper = table.closest('.ent-tablewrap, .table-wrap, .table-wrapper, .table-container');
    const scroll = wrapper || document.createElement('div');
    if (!wrapper) {
      table.before(scroll);
      scroll.append(table);
    }
    scroll.classList.add('portal-table-scroll');
    const tools = document.createElement('div');
    tools.className = 'portal-table-tools';
    const controls = [];
    const trackingTable = table.id === 'wrdTracking';
    const workspace = document.body.hasAttribute("data-portal-workspace");
    const allRows = table.hasAttribute('data-all-rows');
    const existingToolbar = panel.querySelector('.ent-toolbar, input[type="search"]');
    const cell = (row, column) => {
      const cell = row.cells[column];
      return (cell?.querySelector('strong')?.textContent || cell?.textContent || '').trim();
    };
    const brief = table.hasAttribute("data-brief-table");
    if (trackingTable) {
      panel.querySelectorAll('[data-track-filter]').forEach(element => {
        const key = element.dataset.trackFilter;
        controls.push({ element, matches: row => {
          if (key === 'search') return row.textContent.toLowerCase().includes(element.value.trim().toLowerCase());
          if (key === 'wua') return !element.value || row.dataset.wuaCode === element.value;
          if (key === 'status') return !element.value || row.dataset.trackStatus === element.value;
          return true;
        }});
      });
    } else if (!existingToolbar && !brief) {
      const search = document.createElement('input');
      search.type = 'search';
      search.placeholder = 'Search records';
      search.setAttribute('aria-label', 'Search ' + (panel.querySelector('h2')?.textContent.trim() || 'records'));
      tools.append(search);
      controls.push({ element: search, matches: row => row.textContent.toLowerCase().includes(search.value.trim().toLowerCase()) });
    } else if (existingToolbar && !brief) {
      const search = existingToolbar.querySelector('input[type="search"]');
      if (search) controls.push({ element: search, matches: row => row.textContent.toLowerCase().includes(search.value.trim().toLowerCase()) });
    }
    if (!brief && !trackingTable && !table.hasAttribute('data-no-filters')) headers.forEach((heading, column) => {
        const headingText = heading.textContent.trim();
        const label = headingText === 'Supply period' && document.body.dataset.wrdView === 'requests' ? 'Year' : headingText;
        const valueFor = row => label === 'Year' && headingText === 'Supply period'
          ? (cell(row, column).match(/\b\d{4}\b/) || [''])[0] : cell(row, column);
        if (label === 'WUA' && location.pathname.endsWith('/admin/users')) return;
      if (document.body.dataset.wrdView === 'entitlements' && label === 'WUA') return;
        if (!/^(season|year|status|wua(?: code)?|role|crop|cycle|week|supply period)$/i.test(label)) return;
        if (table.id === 'wrdSaved' && /^cycle$/i.test(label)) return;
        const alreadyPresent = Array.from(panel.querySelectorAll('select')).some(select =>
          select.getAttribute('aria-label')?.toLowerCase() === label.toLowerCase());
        if (alreadyPresent) return;
        const isYear = /^year$/i.test(label);
        let values = Array.from(new Set(rows.map(valueFor))).filter(Boolean).sort();
        if (/^season$/i.test(label)) values = [...new Set([...['Kharif','Rabi','Summer'], ...values])].sort();
        if (/^wua(?: code)?$/i.test(label)) values = [...new Set([...['Krushi Vikas','Wagdhara','Chandkapur','Devnagar','Gangajal','Shivganga','Kamdhenu','Vainganga','Whagoba WUA'], ...values])].sort();
        const select = document.createElement('select');
        select.setAttribute('aria-label', label);
        const filterLabels = {WUA: 'All WUAs', Season: 'All seasons', Year: 'All years', Status: 'All statuses',
          Crop: 'All crops', Cycle: 'All cycles', Week: 'All weeks', 'Supply period': 'All supply periods'};
        select.add(new Option(filterLabels[label] || 'All ' + label.toLowerCase(), ''));
        if (isYear) fillYears(select, values, Number(table.dataset.yearMax) || currentYear);
        else {
          const options = label === 'Crop'
            ? [...new Map([...("Banana,Bajra,Chickpea,Cotton,Groundnut,Jowar,Maize,Onion,Paddy,Pigeon pea,Potato,Safflower,Sesame,Soybean,Sugarcane,Sunflower,Vegetables,Wheat".split(',')), ...values].map(value => [value.toLowerCase(), value])).values()].sort()
            : values;
          options.forEach(value => select.add(new Option(value, value)));
        }
        tools.append(select);
        controls.push({ element: select, matches: row => !select.value || valueFor(row).toLowerCase() === select.value.toLowerCase() });
    });
    const wrdView = document.body.dataset.wrdView;
    if (tools.childElementCount) {
      const bar = wrdView === 'requests' ? document.querySelector('.wrd-request-filters')
        : table.id === 'wrdSaved' ? panel.querySelector('.wrd-card-title') : null;
      if (workspace && existingToolbar?.matches(".ent-toolbar")) {
        for (const control of Array.from(tools.children)) existingToolbar.append(control);
      } else if (bar) {
        bar.hidden = false;
        const search = tools.querySelector('input[type="search"]');
        if (search) search.placeholder = wrdView === 'requests' ? 'Search request no. or WUA' : 'Search cycle or ID';
        if (wrdView === 'requests') {
          const clear = document.createElement('button');
          clear.type = 'button';
          clear.className = 'wrd-icon';
          clear.textContent = '\u21ba';
          clear.setAttribute('aria-label', 'Reset filters');
          clear.addEventListener('click', () => { controls.forEach(({element}) => { element.value = ''; }); reset(); });
          tools.append(clear);
        }
        bar.append(tools);
      } else scroll.before(tools);
    }
    const pager = document.createElement('div');
    pager.className = 'portal-pagination';
    const info = document.createElement('span');
    info.setAttribute('aria-live', 'polite');
    const previous = document.createElement('button');
    const next = document.createElement('button');
    previous.textContent = 'Previous';
    next.textContent = 'Next';
    for (const button of [previous, next]) {
      button.type = 'button';
      button.setAttribute('aria-controls', table.id);
    }
    pager.append(info, previous, next);
    scroll.after(pager);
    const wrd = Boolean(document.body.dataset.wrdView);
    const pageLabel = document.createElement('small');
    let pageSize = allRows ? Math.max(1, rows.length) : brief ? 5 : wrd || workspace ? 10 : window.innerHeight < 850 ? 4 : 6;
    if (wrd || workspace) {
      const size = document.createElement('select');
      size.setAttribute('aria-label', 'Rows per page');
      [10, 20, 50].forEach(value => size.add(new Option(value + ' per page', value)));
      size.addEventListener('change', () => { pageSize = Number(size.value); reset(); });
      const sizes = document.createElement('div');
      sizes.className = 'wrd-page-sizes';
      sizes.setAttribute('role', 'group');
      sizes.setAttribute('aria-label', 'Rows per page');
      for (const option of size.options) {
        const button = document.createElement('button');
        button.type = 'button';
        button.textContent = option.value;
        button.dataset.pageSize = option.value;
        button.addEventListener('click', () => { size.value = option.value; size.dispatchEvent(new Event('change')); });
        sizes.append(button);
      }
      if (workspace && !brief && !allRows) {
        const toolbar = panel.querySelector('.ent-toolbar') || tools;
        toolbar.append(size);
      } else if (!workspace) previous.before('Rows per page', sizes);
      next.before(pageLabel);
      previous.textContent = '\u2039';
      next.textContent = '\u203a';
      previous.setAttribute('aria-label', 'Previous page');
      next.setAttribute('aria-label', 'Next page');
    }
    let page = 0;
    function render() {
      const filtered = rows.filter(row => !row.hidden && row.style.display !== 'none'
        && controls.every(control => control.matches(row)));
      const pages = Math.max(1, Math.ceil(filtered.length / pageSize));
      page = Math.max(0, Math.min(page, pages - 1));
      const start = page * pageSize;
      const visible = new Set(filtered.slice(start, start + pageSize));
      const matching = new Set(filtered);
      rows.forEach(row => {
        row.classList.toggle('portal-page-off', !visible.has(row));
        if (wrd || workspace) row.dataset.wrdMatches = matching.has(row) ? '1' : '0';
      });
      info.textContent = filtered.length
        ? (start + 1) + '–' + Math.min(start + pageSize, filtered.length) + ' of ' + filtered.length
        : trackingTable && rows.length === 0 ? 'No WUA data for this season.' : 'No matching records';
      if (trackingTable && rows.length === 0) pager.hidden = true;
      if (allRows) pager.hidden = true;
      if (wrd || workspace) {
        pageLabel.textContent = 'Page ' + (page + 1) + ' of ' + pages;
        pager.querySelectorAll('[data-page-size]').forEach(button =>
          button.setAttribute('aria-pressed', String(Number(button.dataset.pageSize) === pageSize)));
      }
      previous.disabled = page === 0;
      next.disabled = page + 1 === pages;
      previous.hidden = next.hidden = !wrd && pages === 1;
    }
    const reset = () => { page = 0; render(); };
    controls.forEach(({ element }) => {
      element.addEventListener('input', reset);
      element.addEventListener('change', reset);
    });
    if (existingToolbar) {
      new MutationObserver(reset).observe(table, {
        subtree: true, attributes: true, attributeFilter: ['hidden', 'style']
      });
    }
    if (wrd) document.addEventListener('wrd-records-updated', render);
    previous.addEventListener('click', () => { page--; render(); });
    next.addEventListener('click', () => { page++; render(); });
    if (workspace) {
      const toolbar = panel.querySelector('.ent-toolbar') || tools;
      if (!toolbar.isConnected) scroll.before(toolbar);
      const title = document.querySelector('main h1')?.textContent.trim() || reportText('Records');
      const exportRows = () => [headers, ...rows.filter(row => row.dataset.wrdMatches === '1').map(row => Array.from(row.cells))]
        .map(cells => cells.filter((column, index) => headers[index]?.textContent.trim() !== 'Actions')
          .map(column => column.tagName === 'TH' ? reportText(column.textContent.trim()) : column.textContent.trim().replace(/\s+/g, ' ')));
      for (const format of ['PDF', 'CSV']) {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'btn btn-ghost btn-sm';
        button.title = reportText('Export') + ' ' + format;
        button.setAttribute('aria-label', button.title);
        button.classList.add('sc-export-icon', 'sc-export-' + format.toLowerCase());
        button.addEventListener('click', () => {
          const data = exportRows();
          if (format === 'CSV') {
            const filters = Array.from(panel.querySelectorAll('select,input[type="search"]'))
              .filter(control => control.value && control.getAttribute('aria-label') !== 'Rows per page' && !control.matches('select[data-ignore-export]'))
              .map(control => (reportText(control.getAttribute('aria-label') || 'Search') + ': ' + (control.selectedOptions?.[0]?.textContent || control.value)));
            const generated = new Intl.DateTimeFormat(reportLocale(), { timeZone: 'Asia/Kolkata', dateStyle: 'medium', timeStyle: 'short' }).format(new Date());
            const exportData = [['SinchAI'], [title], [reportText('Generated') + ': ' + generated + ' IST'],
              [reportText('Generated by') + ': ' + (document.querySelector('.user-chip strong')?.textContent.trim() || '-')],
              [reportText('Filters') + ': ' + (filters.join('; ') || reportText('None'))], [], ...data];
            const csv = exportData.map(row => row.map(value => {
              const safe = /^[=+@-]/.test(value) && !/^-?\d+(\.\d+)?$/.test(value) ? "'" + value : value;
              return '"' + safe.replace(/"/g, '""') + '"';
            }).join(',')).join('\r\n');
            const link = document.createElement('a');
            link.href = URL.createObjectURL(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }));
            link.download = 'sinchai-' + table.id + '.csv';
            link.click();
            setTimeout(() => URL.revokeObjectURL(link.href), 1000);
            return;
          }
          const report = document.createElement('article');
          report.className = 'role-print-report';
          const brand = document.createElement('strong');
          brand.textContent = 'SinchAI';
          const heading = document.createElement('h1');
          heading.textContent = title;
          const details = document.createElement('p');
          const filters = Array.from(panel.querySelectorAll('select,input[type="search"]'))
            .filter(control => control.value && control.getAttribute('aria-label') !== 'Rows per page' && !control.matches('select[data-ignore-export]'))
            .map(control => (control.getAttribute('aria-label') || 'Search') + ' ' + control.value);
          const user = document.querySelector('.user-chip strong')?.textContent.trim();
          const generated = new Intl.DateTimeFormat(reportLocale(), { timeZone: 'Asia/Kolkata', dateStyle: 'medium', timeStyle: 'short' }).format(new Date());
          details.textContent = reportText('Generated') + ': ' + generated + ' IST' + (user ? ' · ' + reportText('Generated by') + ' ' + user : '') + ' · ' +
            (data.length - 1) + ' ' + reportText('Records') + (filters.length ? ' · ' + reportText('Filters') + ': ' + filters.map(filter => reportText(filter)).join(' · ') : '');
          const output = document.createElement('table');
          data.forEach((values, index) => {
            const row = (index === 0 ? output.createTHead() : output.tBodies[0] || output.createTBody()).insertRow();
            values.forEach(value => {
              const cell = document.createElement(index === 0 ? 'th' : 'td');
              cell.textContent = value;
              row.append(cell);
            });
          });
          report.append(brand, heading, details, output);
          document.body.append(report);
          document.body.classList.add('role-printing');
          const cleanup = () => {
            document.body.classList.remove('role-printing');
            report.remove();
          };
          window.addEventListener('afterprint', cleanup, { once: true });
          window.print();
        });
        toolbar.append(button);
      }
    }
    render();
  });
})();
/* Keep secondary work areas reachable from the top of a desktop workspace. */
(() => {
  const main = document.querySelector('.portal-has-nav main:not(.map-shell)');
  if (!main || document.body.dataset.wrdView || document.body.hasAttribute('data-portal-workspace')) return;
  const sections = Array.from(main.children).filter(section =>
    section.matches('.portal-split:not(.portal-dashboard), .ent-card, .water-card, .card') &&
    section.querySelector('h2') && !section.hidden);
  if (sections.length < 2) return;
  const tabs = document.createElement('div');
  tabs.className = 'portal-section-buttons';
  sections[0].before(tabs);
  const desktop = matchMedia('(min-width:901px)');
  let active = 0;
  function render() {
    sections.forEach((section, index) => {
      section.classList.toggle('portal-section-inactive', desktop.matches && index !== active);
      tabs.children[index].setAttribute('aria-pressed', String(index === active));
    });
    tabs.hidden = !desktop.matches;
  }
  sections.forEach((section, index) => {
    const button = document.createElement('button');
    button.type = 'button';
    button.textContent = section.querySelector('h2').textContent.trim();
    button.className = 'btn btn-ghost btn-sm';
    button.addEventListener('click', () => { active = index; render(); main.scrollTop = 0; window.dispatchEvent(new Event('resize')); });
    tabs.append(button);
  });
  render();
  desktop.addEventListener('change', render);
})();
/* Keep descriptive guidance accessible while giving the records first priority. */
(() => {
  const main = document.querySelector('main:not(.map-shell)');
  if (!main) return;
  for (const paragraph of main.querySelectorAll('.ent-head p, .page-header p, .dash-head p')) {
    if (paragraph.children.length || paragraph.hasAttributes() || paragraph.textContent.trim().length < 75) continue;
    const guide = document.createElement('details');
    guide.className = 'portal-page-guide';
    const label = document.createElement('summary');
    label.textContent = 'About this page';
    paragraph.before(guide);
    guide.append(label, paragraph);
  }
})();
