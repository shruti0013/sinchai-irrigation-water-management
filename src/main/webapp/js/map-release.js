/* Release cycles on the map: colour-coded WUA boundaries for a selected cycle and release figures in the WUA panel.
   Uses only the existing release cycle / WUA release records (via /gis/release-map). Needs one line in map.js:
       window.SinchMap = { view: view, service: service };                                                      */
require(["esri/rest/query", "esri/Graphic", "esri/layers/GraphicsLayer", "esri/geometry/geometryEngine", "esri/geometry/Point"], function (query, Graphic, GraphicsLayer, geometryEngine, Point) {

  document.documentElement.setAttribute("data-release-js", "17");
  if (window.console) { console.info("Map UI: map-release.js v17"); }
  var WUA_LAYER_ID = 6;                 // "WUA Boundary" sublayer of the GIS service
  var CANAL_LAYER_ID = 5;               // "Canal Network"
  var DAM_LAYER_IDS = [2, 1, 3];         // Dam Bund first, then Dam Location / Dam Wall fallbacks
  var KEY_FIELD = "WUA_Code";           // same field map.js uses to match the database
  /* Release-path rules. A route is only drawn when the canal lines really connect the dam to a canal that serves the WUA. */
  var JOIN_TOL_M = 25;                  // canal line ends closer than this are treated as joined
  var DAM_SNAP_M = 2000;                // the dam must be within this distance of the canal network
  var WUA_EDGE_M = 60;                  // a canal this close to the WUA boundary still counts as serving it
  var ROUTE_MS = 7000;                  // time to draw a whole route at speed 1x
  var STEP_MS = 3000;                   // time per cycle during playback at speed 1x
  var MAX_CANALS = 30000;

  var COLORS = {
    participating: [47, 127, 208],      // water scheduled in this cycle
    pending:       [224, 162, 26],      // requirement left, nothing scheduled in this cycle
    fulfilled:     [46, 158, 107],      // nothing left to release
    none:          [138, 148, 160]      // no approved quantity for this season / year
  };
  var LABELS = {
    participating: "Scheduled for this cycle",
    pending: "Approved, not scheduled in this cycle",
    fulfilled: "Approved requirement released",
    none: "No approved quantity"
  };
  var STATUS = { DRAFT: "Draft", SCHEDULE_GENERATED: "Schedule generated", CONFIRMED: "Confirmed", CLOSED: "Closed", CANCELLED: "Cancelled" };

  var ctx = document.body.getAttribute("data-ctx") || "";
  var $ = function (id) { return document.getElementById(id); };
  var esc = function (v) {
    return String(v == null ? "" : v).replace(/[&<>"']/g, function (c) {
      return ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c];
    });
  };
  var mcm = function (v) { return (Number(v) || 0).toFixed(3) + " MCM"; };
  function normalize(v) { var t = String(v == null ? "" : v).trim(); return /^\d+\.0+$/.test(t) ? t.replace(/\.0+$/, "") : t; }
  function attr(attrs, name) {
    var k = Object.keys(attrs || {}).filter(function (x) { return x.toLowerCase() === name.toLowerCase(); })[0];
    return k ? attrs[k] : null;
  }
  function getJson(url) {
    return fetch(url, { credentials: "same-origin", headers: { "Accept": "application/json" } }).then(function (r) {
      if (r.status === 401) { window.top.location.replace(ctx + "/index.jsp?expired=1"); throw new Error("session-expired"); }
      if (!r.ok) { throw new Error("HTTP " + r.status); }
      return r.json();
    });
  }

  var cycles = [], wuaDirectory = [], current = null, byCode = {}, features = null, layer = null, seq = 0;
  var cyclePlaying = false;             // true while "Play all cycles" runs: only then does water pulse along the paths
  var api = null;                       // { view, service } from map.js

  /* ------------------------------------------------------------ card */
  var card = document.createElement("aside");
  card.id = "relMapCard";
  card.className = "relmap";
  card.hidden = true;
  card.innerHTML =
    '<div class="relmap-head"><strong>Release cycle animation</strong>' +
    '<span class="rm-head-tools">' +
    '<button type="button" class="rm-ic" id="relLegendBtn" aria-expanded="false" aria-controls="relLegendBox" aria-label="Legend" title="Legend: what the colours mean">' +
      '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 6h11M9 12h11M9 18h11"/><rect x="3.2" y="4.2" width="3.6" height="3.6" rx=".8"/><rect x="3.2" y="10.2" width="3.6" height="3.6" rx=".8"/><rect x="3.2" y="16.2" width="3.6" height="3.6" rx=".8"/></svg></button>' +
    '<button type="button" class="rm-ic" id="relPathBtn" aria-expanded="false" aria-controls="relPathBox" aria-label="Canal path" title="Canal path followed by the water">' +
      '<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="5" cy="6" r="2.2"/><circle cx="19" cy="18" r="2.2"/><path d="M7 6h5.5a3.5 3.5 0 0 1 0 7h-1a3.5 3.5 0 0 0 0 7H17"/></svg></button>' +
    '<button type="button" id="relMapToggle" aria-label="Close" title="Close">&times;</button></span></div>' +
    '<div class="relmap-body" id="relMapBody">' +
    '<label for="relSeason">Season</label><select class="search-input" id="relSeason"></select>' +
    '<label for="relYear">Year</label><select class="search-input" id="relYear"></select>' +
    '<label for="relWua">WUA</label><select class="search-input" id="relWua"><option value="">Select a WUA</option></select>' +
    '<div class="relmap-play">' +
      '<button type="button" class="btn btn-primary btn-sm" id="relPlay">&#9654; Play</button>' +
      '<button type="button" class="btn btn-ghost btn-sm" id="relPause" disabled aria-label="Pause">&#10074;&#10074;</button>' +
      '</div>' +
    '<progress id="relProgress" value="0" max="1" aria-label="Cycle playback progress" hidden></progress>' +
    '<div class="relmap-seq" id="relSeq"></div><div class="relmap-note" id="relMapNote"></div>' +
    '<div class="rm-box" id="relLegendBox" hidden></div>' +
    '<div class="rm-box" id="relPathBox" hidden></div>' +
    '<div hidden><select id="relMapSel"></select><div id="relMapInfo"></div><ul id="relMapLegend"></ul>' +
    '<input type="checkbox" id="relPaths"><div id="relRouteNote"></div><select id="relSpeed"><option value="1">1</option></select>' +
    '<button type="button" id="relRoutePlay"></button><button type="button" id="relRoutePause"></button></div></div>';

  /* ------------------------------------------------------------ polygons */
  function ensureFeatures() {
    if (features) { return Promise.resolve(features); }
    return query.executeQueryJSON(api.service.url + "/" + WUA_LAYER_ID, {
      where: "1=1", outFields: ["*"], returnGeometry: true, outSpatialReference: api.view.spatialReference
    }).then(function (res) {
      features = res.features || [];
      return features;
    });
  }

  function symbol(state) {
    var c = COLORS[state] || COLORS.none;
    return { type: "simple-fill", color: [c[0], c[1], c[2], 0.5], outline: { color: [c[0], c[1], c[2], 1], width: 2.2 } };
  }

  function filterTaluka() { return (api && api.filters && api.filters.taluka) || ""; }
  function wuaVisible(f) {
    var t = filterTaluka();
    var one = (api && api.filters && api.filters.wua) || "";
    if (one && normalize(attr(f.attributes, KEY_FIELD)) !== normalize(one)) { return false; }
    return !t || String(attr(f.attributes, "Taluka_Name")) === t;
  }
  function codeVisible(code) {
    if (!filterTaluka() && !(api && api.filters && api.filters.wua)) { return true; }
    var hit = (features || []).filter(function (f) { return normalize(attr(f.attributes, KEY_FIELD)) === normalize(code); })[0];
    return hit ? wuaVisible(hit) : true;
  }

  function stateOfCode(code) {
    var w = byCode[normalize(code)];
    return w ? w.state : "none";
  }

  function paint() {
    if (!layer) { return; }
    layer.removeAll();
    if (!current || card.hidden) { return; }
    var counts = { participating: 0, pending: 0, fulfilled: 0, none: 0 };
    features.forEach(function (f) {
      if (!wuaVisible(f)) { return; }
      var code = attr(f.attributes, KEY_FIELD);
      var st = stateOfCode(code);
      counts[st]++;
      layer.add(new Graphic({ geometry: f.geometry, symbol: symbol(st) }));
    });
    renderLegend(counts);
  }

  var LEGEND_LINES = [
    { kind: "line", color: "rgb(20,20,20)", w: 3, text: "Selected WUA boundary" },
    { kind: "line", color: "rgb(244,172,14)", w: 4, text: "Canal path from the dam to the WUA" },
    { kind: "line", color: "rgb(240,140,30)", w: 3, text: "Canals inside the selected WUA" },
    { kind: "line", color: "rgb(110,100,130)", w: 2, text: "Link from the dam to the canal network" },
    { kind: "line", color: "rgb(0,190,255)", w: 4, text: "Water moving along the path (animation)" }
  ];
  var lastCounts = null;
  function buildLegendBox(counts) {
    lastCounts = counts || lastCounts; counts = lastCounts;
    var box = $("relLegendBox");
    if (!box) { return; }
    var html = '<div class="rm-box-title">WUA colours (this cycle)</div><ul class="rm-key">';
    ["participating", "pending", "fulfilled", "none"].forEach(function (k) {
      var c = COLORS[k];
      html += '<li><i class="rm-sw" style="background:rgba(' + c.join(",") + ',.5);border-color:rgb(' + c.join(",") + ')"></i><span>' +
              esc(LABELS[k]) + '</span><b>' + (counts ? counts[k] : "") + '</b></li>';
    });
    html += '</ul><div class="rm-box-title">Paths</div><ul class="rm-key">';
    LEGEND_LINES.forEach(function (l) {
      html += '<li><i class="rm-ln" style="background:' + l.color + ';height:' + l.w + 'px"></i><span>' + esc(l.text) + '</span></li>';
    });
    box.innerHTML = html + '</ul>';
  }

  /* ---- canal names followed by the selected WUA's route ---- */
  var lastRoute = { code: null, names: [], connected: false };
  function renderPathBox() {
    var box = $("relPathBox");
    if (!box) { return; }
    var w = lastRoute.code ? byCode[normalize(lastRoute.code)] : null;
    var html = '<div class="rm-box-title">Canal path followed</div>';
    if (!lastRoute.code) {
      html += '<p class="rm-empty">Select a WUA to see the canals its water follows.</p>';
    } else if (!lastRoute.connected || !lastRoute.names.length) {
      html += '<p class="rm-empty">A verified canal path from the dam is not available for ' + esc(w ? w.name : "this WUA") + '.</p>';
    } else {
      html += '<ol class="rm-path"><li>Dam</li>' + lastRoute.names.map(function (n) { return '<li>' + esc(n) + '</li>'; }).join("") +
              '<li>' + esc(w ? w.name : "WUA") + '</li></ol>';
    }
    box.innerHTML = html;
  }

  function renderLegend(counts) {
    buildLegendBox(counts);
    var html = "";
    ["participating", "pending", "fulfilled", "none"].forEach(function (k) {
      var c = COLORS[k];
      html += '<li><i style="background:rgba(' + c.join(",") + ',.55);border-color:rgb(' + c.join(",") + ')"></i>' +
              esc(LABELS[k]) + ' <b>' + counts[k] + '</b></li>';
    });
    $("relMapLegend").innerHTML = html;
  }

  /* ------------------------------------------------------------ select a cycle */
  function select(id) {
    var mine = ++seq;
    if (!id) {
      current = null; byCode = {};
      if (layer) { layer.removeAll(); }
      clearRoutes();
      $("relMapInfo").innerHTML = ""; $("relMapLegend").innerHTML = ""; $("relMapNote").textContent = "";
      $("relMapSel").value = "";
      fillWuaList(); updateSeq();
      refreshPanel();
      return;
    }
    $("relMapNote").textContent = "Loading...";
    Promise.all([
      getJson(ctx + "/gis/release-map?cycleId=" + encodeURIComponent(id)),
      ensureFeatures().catch(function () { features = []; return features; })
    ])
      .then(function (r) {
        if (mine !== seq) { return; }
        current = r[0].cycle;
        byCode = {};
        r[0].wuas.forEach(function (w) { byCode[normalize(w.code)] = w; });
        var sched = 0, act = 0, anyAct = false;
        r[0].wuas.forEach(function (w) {
          if (w.selected) { sched += w["final"]; }
          if (w.actual != null) { act += w.actual; anyAct = true; }
        });
        $("relMapInfo").innerHTML =
          '<div><b>' + esc(current.season) + ' ' + current.year + ' &middot; Cycle ' + current.no + '</b> ' +
          '<span class="relmap-st">' + esc(STATUS[current.status] || current.status) + '</span></div>' +
          '<div class="muted">' + esc(current.start) + ' to ' + esc(current.end) + '</div>' +
          '<div>Available ' + mcm(current.available) + '</div>' +
          '<div>Scheduled ' + mcm(sched) + (anyAct ? ' &middot; Actual ' + mcm(act) : '') + '</div>';
        $("relMapNote").textContent = features.length ? "" : "No WUA boundaries were returned by the GIS service.";
        paint();
        $("relMapSel").value = String(current.id);
        updateSeq();
        fillWuaList();
        refreshPanel();
        afterCycleChange();
        if (card.hidden && pendingCode && byCode[pendingCode]) { emitHistory(pendingCode, true); }
      })
      .catch(function (err) {
        if (mine !== seq || err.message === "session-expired") { return; }
        console.error("Release cycle on map failed:", err);
        $("relMapNote").textContent = "Could not load the release data (" + err.message + ").";
      });
  }

  /* ------------------------------------------------------------ WUA panel: "Release" tab (the panel itself is built in map.js) */
  function panelCode() {
    var sub = $("wuaInfoSub");
    var m = sub && /WUA Code:\s*(\S+)/.exec(sub.textContent || "");
    return m ? normalize(m[1]) : null;
  }

  function b(v) { return "<b>" + mcm(v) + "</b>"; }

  function sentence(w) {
    var rem = b(w.remaining), app = b(w.approved);
    if (w.state === "fulfilled") {
      return "All approved water (" + app + ") has been released. " +
        (w.selected && w["final"] > 0
          ? "This cycle scheduled " + b(w["final"]) + (w.actual == null ? "." : " and released " + b(w.actual) + ".")
          : "This WUA did not need water in this cycle.");
    }
    if (w.state === "participating") {
      return "This cycle scheduled " + b(w["final"]) +
        (w.actual == null ? ", and the release is not recorded yet. " : " and released " + b(w.actual) + ". ") +
        rem + " of the approved " + app + " is still to come.";
    }
    return (w.selected ? "This WUA was selected, but no water was scheduled for it in this cycle. "
                       : "This WUA was not selected for this cycle. ") +
           rem + " of the approved " + app + " is still waiting.";
  }

  function stateTitle(w) {
    if (w.state === "participating") { return "Scheduled in this cycle"; }
    if (w.state === "fulfilled") { return "Fulfilled"; }
    return w.selected ? "Selected, nothing scheduled" : "Not selected in this cycle";
  }

  function kv(label, html) { return "<tr><th>" + esc(label) + "</th><td>" + html + "</td></tr>"; }

  function releaseHtml(code) {
    if (!current) { return ""; }
    var cyc = '<div class="rp-cycle">' + esc(current.season) + " " + current.year + " &middot; Cycle " + current.no +
              " &middot; " + esc(STATUS[current.status] || current.status) + "</div>";
    var w = byCode[code];
    if (!w) {
      return cyc + '<div class="rp-status st-none"><div class="rp-st-title">No approved quantity</div>' +
             "<p>This WUA has no approved water for this season and year, so nothing is scheduled for it.</p></div>";
    }
    var pct = Math.max(0, Math.min(100, Number(w.pct) || 0));
    return cyc +
      '<div class="rp-status st-' + esc(w.state) + '"><div class="rp-st-title">' + esc(stateTitle(w)) + "</div></div>" +
      '<div class="rp-prog"><div class="rp-progtop"><b>' + pct.toFixed(1) + "%</b> of the approved water has been released</div>" +
      '<div class="rp-bar"><i style="width:' + pct + '%"></i></div></div>' +
      '<table class="wp-kv">' +
      kv("Approved quantity", mcm(w.approved)) +
      kv("This cycle: scheduled by WRD", w.selected ? mcm(w["final"]) : "Not selected") +
      kv("This cycle: actual release", w.actual == null ? "Not recorded yet" : mcm(w.actual)) +
      kv("Released so far (all cycles)", mcm(w.cumulative)) +
      kv("Remaining requirement", mcm(w.remaining)) +
      "</table>" +
      '<div class="rp-route"><button type="button" class="btn btn-primary btn-sm" id="rpPlayRoute">Play water route to this WUA</button>' +
      '<div class="relmap-route" id="rpRouteNote"></div></div>';
  }

  function refreshPanel() {
    var pc = panelCode();
    var panel = $("wuaInfoPanel");
    if (!panel) { return; }
    if (current && pc && byCode[pc] && $("relWua") && $("relWua").value !== pc) {
      $("relWua").value = pc; showRoute(pc, false);          // clicking a WUA on the map also selects its route
    }
    if (current && pc && byCode[pc]) dispatchWua(byCode[pc]);

  }

  var panelObserver = new MutationObserver(function () {
    if ($("wuaInfoPanel") && !$("wuaInfoPanel").hidden) { refreshPanel(); }
  });

  /* While a WUA is open the card folds away what the WUA does not need (colour key, cycle stepping) so both stay readable. */
  /* ------------------------------------------------------------ canal network (built once, only when needed) */
  var graphPromises = Object.create(null), routeCache = {};
  var routeLayer = null, pathsLayer = null, selectedWuaLayer = null;

  function isGeographic() { var sr = api.view.spatialReference; return !!(sr && (sr.isGeographic || sr.wkid === 4326)); }
  function metres(m) { return isGeographic() ? m / 111320 : m; }       // projected maps are in metres (Web Mercator close enough)

  function collect(geom, out) {                                          // every vertex of a point / line / polygon
    if (!geom) { return; }
    if (typeof geom.x === "number" && typeof geom.y === "number") { out.push([geom.x, geom.y]); }
    (geom.paths || geom.rings || []).forEach(function (part) { part.forEach(function (pt) { out.push([pt[0], pt[1]]); }); });
  }

  function queryAll(layerId, maxTotal) {                                  // pages through the service limit
    var all = [];
    function page(start) {
      return query.executeQueryJSON(api.service.url + "/" + layerId, {
        where: "1=1", outFields: ["*"], returnGeometry: true, outSpatialReference: api.view.spatialReference, start: start, num: 1000
      }).then(function (fs) {
        var got = fs.features || [];
        all = all.concat(got);
        if (fs.exceededTransferLimit && got.length && all.length < maxTotal) { return page(start + got.length); }
        return all;
      });
    }
    return page(0);
  }

  function labelOf(attrs) {
    var keys = Object.keys(attrs || {});
    var pick = keys.filter(function (k) { return /^(canal_?name|cnl_?name|name|canal)$/i.test(k); })[0] ||
               keys.filter(function (k) { return /name/i.test(k); })[0];
    var v = pick ? attrs[pick] : null;
    return v === null || v === undefined || String(v).trim() === "" ? null : String(v).trim();
  }

  /* Graph of the canal lines: a node per vertex (vertices within JOIN_TOL_M are one node), an edge per line segment. */
  function buildGraph(canals) {
    var tol = metres(JOIN_TOL_M), cell = {}, xs = [], ys = [], adj = [], nodeLines = [];
    function nodeAt(x, y) {
      var cx = Math.floor(x / tol), cy = Math.floor(y / tol);
      for (var dx = -1; dx <= 1; dx++) {
        for (var dy = -1; dy <= 1; dy++) {
          var ids = cell[(cx + dx) + "," + (cy + dy)];
          if (!ids) { continue; }
          for (var i = 0; i < ids.length; i++) {
            var n = ids[i], ex = xs[n] - x, ey = ys[n] - y;
            if (ex * ex + ey * ey <= tol * tol) { return n; }
          }
        }
      }
      var id = xs.length; xs.push(x); ys.push(y); adj.push([]); nodeLines.push([]);
      (cell[cx + "," + cy] = cell[cx + "," + cy] || []).push(id);
      return id;
    }
    canals.forEach(function (f, li) {
      ((f.geometry && f.geometry.paths) || []).forEach(function (path) {
        var prev = -1;
        path.forEach(function (pt) {
          var n = nodeAt(pt[0], pt[1]);
          if (nodeLines[n].indexOf(li) < 0) { nodeLines[n].push(li); }
          if (prev >= 0 && prev !== n) {
            var w = Math.hypot(xs[n] - xs[prev], ys[n] - ys[prev]);
            adj[prev].push({ to: n, w: w, line: li });
            adj[n].push({ to: prev, w: w, line: li });
          }
          prev = n;
        });
      });
    });
    return { xs: xs, ys: ys, adj: adj, nodeLines: nodeLines, canals: canals };
  }

  function dijkstra(g, src) {
    var n = g.xs.length, dist = new Array(n), prev = new Array(n), prevLine = new Array(n);
    for (var i = 0; i < n; i++) { dist[i] = Infinity; prev[i] = -1; }
    dist[src] = 0;
    var heap = [[0, src]];
    function push(item) {
      heap.push(item); var c = heap.length - 1;
      while (c > 0) { var p = (c - 1) >> 1; if (heap[p][0] <= heap[c][0]) { break; } var t = heap[p]; heap[p] = heap[c]; heap[c] = t; c = p; }
    }
    function pop() {
      var top = heap[0], last = heap.pop();
      if (heap.length) {
        heap[0] = last; var c = 0;
        for (;;) {
          var l = 2 * c + 1, r = l + 1, m = c;
          if (l < heap.length && heap[l][0] < heap[m][0]) { m = l; }
          if (r < heap.length && heap[r][0] < heap[m][0]) { m = r; }
          if (m === c) { break; }
          var t = heap[m]; heap[m] = heap[c]; heap[c] = t; c = m;
        }
      }
      return top;
    }
    while (heap.length) {
      var cur = pop();
      if (cur[0] > dist[cur[1]]) { continue; }
      g.adj[cur[1]].forEach(function (e) {
        var nd = cur[0] + e.w;
        if (nd < dist[e.to]) { dist[e.to] = nd; prev[e.to] = cur[1]; prevLine[e.to] = e.line; push([nd, e.to]); }
      });
    }
    return { dist: dist, prev: prev, prevLine: prevLine };
  }

  function inPolygon(x, y, rings) {                                       // even-odd rule over all rings
    var inside = false;
    rings.forEach(function (ring) {
      for (var i = 0, j = ring.length - 1; i < ring.length; j = i++) {
        var xi = ring[i][0], yi = ring[i][1], xj = ring[j][0], yj = ring[j][1];
        if ((yi > y) !== (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) { inside = !inside; }
      }
    });
    return inside;
  }
  function nearBoundary(x, y, rings, d) {
    for (var r = 0; r < rings.length; r++) {
      var ring = rings[r];
      for (var i = 1; i < ring.length; i++) {
        var ax = ring[i - 1][0], ay = ring[i - 1][1], bx = ring[i][0], by = ring[i][1];
        var dx = bx - ax, dy = by - ay, len2 = dx * dx + dy * dy;
        var t = len2 ? Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / len2)) : 0;
        if (Math.hypot(x - (ax + t * dx), y - (ay + t * dy)) <= d) { return true; }
      }
    }
    return false;
  }

  /* Loads canals + dam once. Result: { graph, source (node id or -1), tree (shortest paths from the dam), why } */
  async function fillMissingGeometry(layerId, rows, usable) {
    if (!api.getFeatureGeometryByObjectId) { return rows; }
    var cached = new Map();
    if (api.getIdentifiedFeatures) {
      api.getIdentifiedFeatures(layerId).forEach(function (entry) {
        if (usable(entry.geometry)) { cached.set(String(entry.objectId), entry.geometry); }
      });
    }
    var missing = rows.filter(function (row) { return !usable(row.geometry); });
    for (var i = 0; i < missing.length; i += 16) {
      if (layerId === CANAL_LAYER_ID && !card.hidden && $("relRouteNote").textContent.startsWith("Reading the canal network")) {
        setRouteNote("Reading the canal network… " + i + " of " + missing.length + " missing shapes checked.");
      }
      await Promise.all(missing.slice(i, i + 16).map(async function (row) {
        var oid = attr(row.attributes, "OBJECTID") ?? attr(row.attributes, "FID");
        if (oid == null) { return; }
        var geometry = cached.get(String(oid));
        if (!geometry) {
          try {
            var identified = await api.getFeatureGeometryByObjectId(layerId, oid);
            geometry = identified?.geometry;
          } catch (_) { return; }
        }
        if (usable(geometry)) { row.geometry = geometry; }
      }));
    }
    console.info("Release route: Identify recovered " + missing.filter(function (row) {
      return usable(row.geometry);
    }).length + "/" + missing.length + " missing shapes for GIS layer " + layerId + ".");
    return rows;
  }

  function ensureNetwork() {
    var key = "all";
    if (graphPromises[key]) { return graphPromises[key]; }
    graphPromises[key] = Promise.all([damPoints(), queryAll(CANAL_LAYER_ID, MAX_CANALS).then(function (rows) {
        return fillMissingGeometry(CANAL_LAYER_ID, rows, function (geometry) { return !!geometry?.paths?.length; });
      })]).then(function (results) {
        var dam = results[0], features = results[1];
        var canals = features.filter(function (f) { return f.geometry && f.geometry.paths; });
        console.info("Release route canal network:", canals.length + "/" + features.length + " features have polyline geometry.");
        var net = { graph: null, source: -1, tree: null, why: null, dam: dam };
        if (!canals.length) { net.why = "Neither Query nor Identify supplied usable canal polyline geometry."; return net; }
        net.graph = buildGraph(canals);
        if (!dam.length) { net.why = "Neither Query nor Identify supplied usable geometry from the dam layers."; return net; }
        var best = Infinity, g = net.graph;
        for (var n = 0; n < g.xs.length; n++) {
          if (!g.adj[n].length) { continue; }
          for (var d = 0; d < dam.length; d++) {
            var dd = Math.hypot(g.xs[n] - dam[d][0], g.ys[n] - dam[d][1]);
            if (dd < best) { best = dd; net.source = n; net.damAnchor = dam[d]; }
          }
        }
        if (net.source < 0 || best > metres(DAM_SNAP_M)) {
          net.source = -1;
          net.why = Number.isFinite(best)
            ? "Dam snap failed. Nearest connected canal vertex is approximately "
              + (best / metres(1000)).toFixed(2) + " km away in map units (limit "
              + (DAM_SNAP_M / 1000) + " km; " + canals.length + " canal features loaded)."
            : "Dam snap failed. No canal vertices with connected segments were found in "
              + canals.length + " canal features.";
          return net;
        }
        net.tree = dijkstra(g, net.source);
        return net;
    });
    graphPromises[key].catch(function () { delete graphPromises[key]; });
    return graphPromises[key];
  }

  function damPoints() {
    return Promise.all(DAM_LAYER_IDS.map(function (layerId) {
      return query.executeQueryJSON(api.service.url + "/" + layerId, {
        where: "1=1", outFields: ["*"], returnGeometry: true, outSpatialReference: api.view.spatialReference
      }).then(function (fs) {
        return fillMissingGeometry(layerId, fs.features || [], function (geometry) {
          var points = [];
          collect(geometry, points);
          return points.length > 0;
        });
      }).then(function (rows) {
        var pts = [];
        rows.forEach(function (f) { collect(f.geometry, pts); });
        return pts;
      }).catch(function (error) {
        console.warn("Dam layer geometry unavailable:", layerId, error);
        return [];
      });
    })).then(function (points) { return points.flat(); });
  }

  var MAX_ENTRIES = 6;                  // at most this many canals are followed into one WUA (nearest to the dam first)
  var MAX_BRANCHES = 24;                // at most this many branch ends inside one WUA are animated

  /* The path from the dam, cut at the point where it first reaches the WUA boundary. */
  function cutAtPolygon(coords, rings) {
    for (var i = 0; i < coords.length; i++) {
      if (!inPolygon(coords[i][0], coords[i][1], rings)) { continue; }
      if (i === 0) { return null; }                                     // the path starts inside: nothing outside to show
      var a = coords[i - 1], c = coords[i], lo = 0, hi = 1;
      for (var k = 0; k < 24; k++) {                                    // find the crossing point on that segment
        var m = (lo + hi) / 2;
        if (inPolygon(a[0] + (c[0] - a[0]) * m, a[1] + (c[1] - a[1]) * m, rings)) { hi = m; } else { lo = m; }
      }
      var out = coords.slice(0, i);
      out.push([a[0] + (c[0] - a[0]) * hi, a[1] + (c[1] - a[1]) * hi]);
      return out;
    }
    return coords;                                                      // the path only runs along the boundary
  }

  /* Route for one WUA: { status: "route" | "serving" | "none" | "unavailable", routes: [coords...], inside: [canal ids], lines, names, clip, note }
     - routes: one path per canal that enters the WUA, each ending where it reaches the WUA boundary.
     - inside: the canals found inside the WUA that are connected to the dam; only their part inside the WUA is drawn. */
  async function routeFor(code) {
    code = normalize(code);
    if (routeCache[code]) { return Promise.resolve(routeCache[code]); }
    var feat = null;
    (features || []).forEach(function (f) { if (normalize(attr(f.attributes, KEY_FIELD)) === code) { feat = f; } });
    if (!feat || !feat.geometry || !feat.geometry.rings) {
      var literal = "'" + code.replace(/'/g, "''") + "'";
      var where = KEY_FIELD + " = " + literal;
      if (/^\d+$/.test(code)) { where += " OR " + KEY_FIELD + " = '" + code.padStart(2, "0") + "'"; }
      try {
        var result = await query.executeQueryJSON(api.service.url + "/" + WUA_LAYER_ID, {
          where: where, outFields: ["*"], returnGeometry: true, outSpatialReference: api.view.spatialReference
        });
        var rows = result.features || [];
        var polygon = rows.find(function (row) { return row.geometry && row.geometry.rings && row.geometry.rings.length; });
        if (!polygon && rows.length && api.getFeatureGeometryByObjectId) {
          for (var row of rows) {
            var oid = attr(row.attributes, "OBJECTID");
            if (oid == null) { continue; }
            try {
              var identified = await api.getFeatureGeometryByObjectId(WUA_LAYER_ID, oid);
              if (identified && identified.geometry && identified.geometry.rings && identified.geometry.rings.length) {
                row.geometry = identified.geometry;
                polygon = row;
                console.info("Release route: Identify supplied the boundary for WUA " + code + ".");
                break;
              }
            } catch (error) {
              console.warn("Release route: WUA boundary Identify failed for " + code, error);
            }
          }
        }
        if (!polygon) {
          return { status: "unavailable", note: rows.length
            ? "The WUA query found code " + code + ", but neither Query nor Identify supplied a polygon."
            : "The direct WUA query found no feature for code " + code + "." };
        }
        if (feat) { feat.geometry = polygon.geometry; }
        else { feat = polygon; if (features) features.push(polygon); }
      } catch (error) {
        return { status: "unavailable", note: "The direct query for WUA " + code + " failed: " + error.message };
      }
    }
    if (!feat || !feat.geometry || !feat.geometry.rings) {
      return Promise.resolve({ status: "unavailable", note: "The direct WUA query did not return a polygon for this WUA." });
    }
    return ensureNetwork().then(function (net) {
      var g = net.graph, res;
      if (!g) { return { status: "unavailable", note: net.why }; }
      var rings = feat.geometry.rings, ext = feat.geometry.extent, pad = metres(WUA_EDGE_M);
      var inside = [], near = [];
      for (var n = 0; n < g.xs.length; n++) {
        var x = g.xs[n], y = g.ys[n];
        if (ext && (x < ext.xmin - pad || x > ext.xmax + pad || y < ext.ymin - pad || y > ext.ymax + pad)) { continue; }
        if (inPolygon(x, y, rings)) { inside.push(n); } else if (nearBoundary(x, y, rings, pad)) { near.push(n); }
      }
      var cand = inside.length ? inside : near;                         // canals inside the WUA win over canals only passing by
      var clip = inside.length ? "polygon" : "zone";
      var lineSet = {};
      cand.forEach(function (nd) { g.nodeLines[nd].forEach(function (li) { lineSet[li] = true; }); });
      var lines = Object.keys(lineSet).map(Number);
      var names = [];
      lines.forEach(function (li) { var l = labelOf(g.canals[li].attributes); if (l && names.indexOf(l) < 0) { names.push(l); } });

      if (!cand.length) {
        res = { status: "none", lines: [], inside: [], names: [], routes: [],
                note: "No canal was found inside or along the boundary of this WUA, so no serving canal can be shown." };
      } else if (!net.tree) {
        res = { status: "serving", lines: lines, inside: lines, clip: clip, names: names, routes: [],
                note: net.why + " Only the canals at this WUA are shown." };
      } else {
        // for every canal that reaches the WUA: the node nearest to the dam along the canal network
        var best = {}, reach = {};
        cand.forEach(function (nd) {
          var d = net.tree.dist[nd];
          if (!isFinite(d)) { return; }
          g.nodeLines[nd].forEach(function (li) {
            reach[li] = true;
            if (best[li] === undefined || d < net.tree.dist[best[li]]) { best[li] = nd; }
          });
        });
        var entries = Object.keys(best).map(function (li) { return { node: best[li], d: net.tree.dist[best[li]] }; })
                            .sort(function (p, q) { return p.d - q.d; });
        var seen = {}, routes = [], via = {}, total = 0;
        entries.forEach(function (e) {
          if (seen[e.node]) { return; }
          seen[e.node] = true; total++;
          if (routes.length >= MAX_ENTRIES) { return; }
          var coords = [], cur = e.node, local = {};
          while (cur !== -1) {
            coords.push([g.xs[cur], g.ys[cur]]);
            if (net.tree.prev[cur] !== -1) { local[net.tree.prevLine[cur]] = true; }
            cur = net.tree.prev[cur];
          }
          coords.reverse();
          var cut = cutAtPolygon(coords, rings);
          if (!cut || cut.length < 2) { return; }
          var endPt = cut[cut.length - 1], dup = false;                 // two canals can enter at the same spot: draw it once
          routes.forEach(function (rt) {
            var last = rt[rt.length - 1];
            if (Math.hypot(last[0] - endPt[0], last[1] - endPt[1]) < metres(5)) { dup = true; }
          });
          if (dup) { return; }
          routes.push(cut);
          Object.keys(local).forEach(function (li) { via[li] = true; });
        });
        var reachLines = Object.keys(reach).map(Number);

        // the end of every canal branch INSIDE the WUA: inside nodes that no other inside node is fed from
        var branches = [];
        if (inside.length) {
          var inSet = {}, hasChild = {};
          inside.forEach(function (nd) { inSet[nd] = true; });
          inside.forEach(function (nd) {
            if (!isFinite(net.tree.dist[nd])) { return; }
            var pv = net.tree.prev[nd];
            if (pv !== -1 && inSet[pv]) { hasChild[pv] = true; }
          });
          inside.filter(function (nd) { return isFinite(net.tree.dist[nd]) && !hasChild[nd]; })
                .sort(function (p1, q1) { return net.tree.dist[q1] - net.tree.dist[p1]; })
                .slice(0, MAX_BRANCHES)
                .forEach(function (leaf) {
                  var coords = [], cur = leaf;
                  while (cur !== -1) {
                    coords.push([g.xs[cur], g.ys[cur]]);
                    if (net.tree.prev[cur] !== -1) { via[net.tree.prevLine[cur]] = true; }
                    cur = net.tree.prev[cur];
                  }
                  coords.reverse();
                  if (coords.length > 1) { branches.push(coords); }
                });
        }
        if (!routes.length && !branches.length) {
          res = { status: "serving", lines: lines, inside: reachLines.length ? reachLines : lines, clip: clip, names: names, routes: [],
                  note: "The canals at this WUA are not connected to the dam in the canal data, so no route is drawn. Only the canals at this WUA are shown." };
        } else {
          var routeNames = [];
          Object.keys(via).forEach(function (li) { var l = labelOf(g.canals[li].attributes); if (l && routeNames.indexOf(l) < 0) { routeNames.push(l); } });
          reachLines.forEach(function (li) { var l = labelOf(g.canals[li].attributes); if (l && routeNames.indexOf(l) < 0) { routeNames.push(l); } });
          res = { status: "route", routes: routes, branches: branches, lines: lines, inside: reachLines, clip: clip, names: routeNames,
                  note: "Release path: dam \u2192 canal network \u2192 WUA. " +
                        (routes.length > 1 ? routes.length + " canals bring water into this WUA" + (routes.length >= MAX_ENTRIES ? " (the " + MAX_ENTRIES + " nearest to the dam are shown)" : "") + ". " : "") +
                        (inside.length ? "Orange lines are the canals inside the WUA" + (branches.length > 1 ? " (" + branches.length + " branch ends)" : "") + "." : "The canal runs along the WUA boundary.") };
        }
      }
      routeCache[code] = res;
      return res;
    });
  }

  /* ------------------------------------------------------------ drawing + animation */
  function sr() { return api.view.spatialReference; }
  function setRouteNote(text) {                       // the same note in the Release cycle card and in the WUA's Release tab
    var a = $("relRouteNote"), b2 = $("rpRouteNote"), visible = $("relMapNote");
    if (a) { a.textContent = text; }
    if (b2) { b2.textContent = text; }
    if (visible && !card.hidden) { visible.textContent = text; }
  }
  function lineGraphic(coords, color, width, alpha) {
    return new Graphic({ geometry: { type: "polyline", paths: [coords], spatialReference: sr() },
      symbol: { type: "simple-line", color: [color[0], color[1], color[2], alpha == null ? 1 : alpha], width: width, cap: "round", join: "round" } });
  }
  function multiLine(paths, color, width) {            // ONE graphic for many paths keeps every frame cheap
    return new Graphic({ geometry: { type: "polyline", paths: paths, spatialReference: sr() },
      symbol: { type: "simple-line", color: color, width: width, cap: "round", join: "round" } });
  }
  function multiPoint(points, size, color, outline) {
    return new Graphic({ geometry: { type: "multipoint", points: points, spatialReference: sr() },
      symbol: { type: "simple-marker", style: "circle", size: size, color: color,
                outline: outline || { color: [0, 0, 0, 0], width: 0 } } });
  }
  function flyTo(target) {
    if (!target || !api.view.goTo) { return; }
    try { api.view.goTo(target, { duration: 1300, easing: "ease-in-out" }).catch(function () {}); } catch (e) { /* keep the current view */ }
  }

  /* ---- the water front for ONE WUA ----------------------------------------------------------------
     anim.routes: one path per canal branch, each from the dam all the way to the end of that branch inside the WUA.
     All fronts travel at the same speed, so they share the trunk canal and split apart where the canals branch. */
  var PLAYBACK_METRES_PER_SECOND = 2000; // visual playback rate at 1x, not a hydraulic velocity
  var RIPPLE_MS = 1300;
  var anim = { routes: [], dist: 0, maxLen: 0, entryLen: 0, playing: false, raf: 0, last: 0, startAt: 0,
               graphics: [], ripples: [], focus: null, overview: null };

  function clearRoutes() {
    stopAnim(); stopPulse();
    anim.routes = []; anim.graphics = []; anim.ripples = []; anim.focus = null; anim.overview = null;
    if (routeLayer) { routeLayer.removeAll(); }
    if (pathsLayer) { pathsLayer.removeAll(); }
    setRouteNote("");
    setRouteButtons(false);
  }

  function setRouteButtons(canPlay) {
    $("relRoutePlay").disabled = !canPlay || anim.playing;
    $("relRoutePause").disabled = !canPlay || !anim.playing;
  }

  function stopAnim() { anim.playing = false; if (anim.raf) { cancelAnimationFrame(anim.raf); anim.raf = 0; } }

  function speed() { return parseFloat($("relSpeed").value) || 1; }

  function prepRoutes(list) {
    return list.map(function (coords) {
      var cum = [0];
      for (var i = 1; i < coords.length; i++) {
        cum.push(cum[i - 1] + Math.hypot(coords[i][0] - coords[i - 1][0], coords[i][1] - coords[i - 1][1]));
      }
      return { coords: coords, cum: cum, total: cum[cum.length - 1], start: coords.startDistance || 0, done: false };
    }).filter(function (r) { return r.total > 0; });
  }

  function pointAt(rt, d) {                                              // position along one route after distance d
    var c = rt.cum, lo = 0, hi = c.length - 1;
    while (lo < hi) { var mid = (lo + hi) >> 1; if (c[mid] < d) { lo = mid + 1; } else { hi = mid; } }
    var i = Math.max(1, lo), a = rt.coords[i - 1], q = rt.coords[i], span = c[i] - c[i - 1] || 1, t = Math.max(0, Math.min(1, (d - c[i - 1]) / span));
    return { i: i, x: a[0] + (q[0] - a[0]) * t, y: a[1] + (q[1] - a[1]) * t };
  }

  /* One frame: draw only the moving water markers over the regular canal layer. */
  function drawProgress(now) {
    now = now || performance.now();
    anim.graphics.forEach(function (gr) { routeLayer.remove(gr); });
    var trails = [], streaks = [], ends = [], fronts = [];
    anim.routes.forEach(function (rt) {
      var localDist = Math.max(0, anim.dist - (rt.start || 0));
      if (localDist <= 0) {
        if (anim.dist === 0 && (rt.start || 0) === 0 && fronts.length === 0) {
          fronts.push(rt.coords[0]);
        }
        return;
      }
      var p = pointAt(rt, Math.min(localDist, rt.total)), part = rt.coords.slice(0, p.i);
      part.push([p.x, p.y]);
      if (localDist < rt.total) { fronts.push([p.x, p.y]); }
      if (part.length > 1) { trails.push(part); }
      var spacing = anim.maxLen * 0.045;
      for (var offset = (now / 1500 % 1) * spacing; offset < Math.min(rt.total, localDist); offset += spacing) {
        var from = pointAt(rt, offset);
        var to = pointAt(rt, Math.min(offset + spacing * 0.23, rt.total, localDist));
        var streak = rt.coords.slice(from.i, to.i);
        streak.unshift([from.x, from.y]); streak.push([to.x, to.y]);
        streaks.push(streak);
      }
      if (localDist >= rt.total) {
        ends.push([p.x, p.y]);
        if (!rt.done) { rt.done = true; if (anim.playing) { anim.ripples.push({ x: p.x, y: p.y, t0: now }); } }
      }
    });
    var gs = [];
    if (trails.length) { gs.push(multiLine(trails, [0, 176, 255, 0.26], 10), multiLine(trails, [0, 143, 239, 1], 4), multiLine(trails, [143, 237, 255, 1], 1.5)); }
    if (streaks.length) { gs.push(multiLine(streaks, [196, 249, 255, 0.95], 2.5)); }
    if (fronts.length) {
      gs.push(multiPoint(fronts, 18, [160, 235, 255, 0.45]),
        multiPoint(fronts, 8, [255, 255, 255, 1], { color: [44, 170, 255, 1], width: 1 }));
    }
    if (ends.length) { gs.push(multiPoint(ends, 9, [255, 255, 255, 1], { color: [45, 50, 50, 1], width: 2 })); }
    anim.ripples = anim.ripples.filter(function (r) { return now - r.t0 < RIPPLE_MS; });
    anim.ripples.forEach(function (r) {
      var a = (now - r.t0) / RIPPLE_MS;
      gs.push(multiPoint([[r.x, r.y]], 9 + 12 * a, [255, 255, 255, 1], { color: [45, 50, 50, 1 - a], width: 2 }));
    });
    anim.graphics = gs;
    routeLayer.addMany(gs);
  }

  var lastPan = -Infinity, cameraPan = null, lastDraw = -Infinity;
  function followWater(now) {
    if (cameraPan || now - lastPan < 650 || anim.dist >= anim.maxLen) { return; }
    var active = anim.routes.filter(function (route) {
      return route.start <= anim.dist && anim.dist < route.start + route.total;
    });
    var route = active.reduce(function (longest, candidate) {
      return !longest || candidate.start + candidate.total > longest.start + longest.total ? candidate : longest;
    }, null);
    if (!route) { return; }
    var position = pointAt(route, anim.dist - route.start);
    var view = api.view;
    var target = new Point({ x: position.x, y: position.y, spatialReference: view.spatialReference });
    var screen = view.toScreen(target);
    if (screen && screen.x > view.width * 0.22 && screen.x < view.width * 0.62 &&
        screen.y > view.height * 0.22 && screen.y < view.height * 0.78) { return; }
    lastPan = now;
    cameraPan = view.goTo({ target: target, scale: view.scale }, { duration: 500, easing: "linear" })
      .catch(function () {}).finally(function () { cameraPan = null; });
  }

  function tick(now) {
    if (!anim.playing) { return; }
    if (now < anim.startAt) { drawProgress(now); anim.raf = requestAnimationFrame(tick); return; }   // short pause while the camera moves
    var dt = Math.max(0, Math.min(now - anim.last, 80)); anim.last = now;                              // ignore long gaps (tab in background)
    if (anim.dist < anim.maxLen) {
      var advance = dt / 1000 * metres(PLAYBACK_METRES_PER_SECOND) * speed();
      anim.dist = Math.min(anim.maxLen, anim.dist + advance);
    }
    if (now - lastDraw >= 33 || (anim.dist >= anim.maxLen && !anim.ripples.length)) {
      lastDraw = now;
      drawProgress(now);
    }
    followWater(now);
    if (anim.dist >= anim.maxLen && !anim.ripples.length) { anim.playing = false; anim.raf = 0; setRouteButtons(true); stopPlay("Route finished."); flyTo(anim.focus); return; }
    anim.raf = requestAnimationFrame(tick);
  }

  function playRoute() {
    if (!anim.routes.length) { return; }
    stopPulse();
    if (anim.dist >= anim.maxLen) {                                    // start again from the dam
      anim.dist = 0; anim.ripples = [];
      anim.routes.forEach(function (r) { r.done = false; });
    }
    var now = performance.now();
    var framing = anim.dist === 0;
    if (framing) {
      var source = anim.routes.find(function (route) { return route.start === 0; }) || anim.routes[0];
      var origin = source.coords[0];
      api.view.scale = 65000;
      api.view.center = new Point({ x: origin[0], y: origin[1], spatialReference: api.view.spatialReference });
      lastPan = now; lastDraw = -Infinity;
    }
    anim.playing = true; anim.last = now; anim.startAt = now + (framing ? 350 : 0);
    setRouteButtons(true);
    if (framing) { drawProgress(now); }
    anim.raf = requestAnimationFrame(tick);
  }
  function pauseRoute() { stopAnim(); setRouteButtons(anim.routes.length > 0); }

  function routeText(w, r) {
    var t = r.note || "";
    if (r.names && r.names.length) { t += " Canal: " + r.names.join(", ") + "."; }
    if (w) {
      t += " Cycle " + current.no + ": scheduled " + mcm(w["final"]) + (w.actual == null ? "" : ", actual " + mcm(w.actual)) + ".";
    }
    return t;
  }

  /* The part of the canals that lies inside the WUA (never the whole canal). */
  function clipGeometry(feat, r) {
    if (!feat || !feat.geometry) { return null; }
    if (r.clip !== "zone") { return feat.geometry; }
    try {
      return isGeographic() ? geometryEngine.geodesicBuffer(feat.geometry, WUA_EDGE_M, "meters")
                            : geometryEngine.buffer(feat.geometry, WUA_EDGE_M, "meters");
    } catch (e) { return null; }
  }

  function insideCanals(r, feat, net) {
    var clip = clipGeometry(feat, r), out = [];
    if (!clip) { return out; }
    (r.inside || []).forEach(function (li) {
      try {
        var cut = geometryEngine.intersect(net.graph.canals[li].geometry, clip);
        (Array.isArray(cut) ? cut : [cut]).forEach(function (c) { if (c) { out.push({ geometry: c, name: labelOf(net.graph.canals[li].attributes) }); } });
      } catch (e) { /* skip a canal that cannot be clipped */ }
    });
    return out;
  }

  function boundsOf(extent, lists) {                                   // extent that holds a WUA and some paths
    var ov = { xmin: extent.xmin, ymin: extent.ymin, xmax: extent.xmax, ymax: extent.ymax };
    lists.forEach(function (coords) { coords.forEach(function (c) {
      if (c[0] < ov.xmin) { ov.xmin = c[0]; } if (c[0] > ov.xmax) { ov.xmax = c[0]; }
      if (c[1] < ov.ymin) { ov.ymin = c[1]; } if (c[1] > ov.ymax) { ov.ymax = c[1]; }
    }); });
    return ov;
  }
  function extentFrom(b) {
    var padX = (b.xmax - b.xmin) * 0.12 || 50, padY = (b.ymax - b.ymin) * 0.12 || 50;
    return { type: "extent", xmin: b.xmin - padX, ymin: b.ymin - padY, xmax: b.xmax + padX, ymax: b.ymax + padY, spatialReference: sr() };
  }

  function highlightSelectedWua(geometry) {
    if (!selectedWuaLayer) { return; }
    selectedWuaLayer.removeAll();
    if (!geometry || !geometry.rings) { return; }
    selectedWuaLayer.add(new Graphic({
      geometry: geometry,
      symbol: { type: "simple-fill", color: [255, 220, 40, 0.12],
        outline: { color: [255, 145, 0, 1], width: 4 } }
    }));
  }

  /* Draws the selected WUA: its outline, the water path from the dam, the canals inside it and the water animation. */
  function showRoute(code, andGo, zoom) {
    stopAnim(); stopPulse();
    anim.routes = []; anim.graphics = []; anim.ripples = []; anim.focus = null; anim.overview = null;
    routeLayer.removeAll(); if (pathsLayer) { pathsLayer.removeAll(); } setRouteButtons(false);
    var mine = ++routeSeq;
    lastRoute = { code: null, names: [], connected: false };
    renderPathBox();
    if (card.hidden || !code || !current) { highlightSelectedWua(null); setRouteNote(""); return Promise.resolve(); }
    var selectedFeature = (features || []).filter(function (f) {
      return normalize(attr(f.attributes, KEY_FIELD)) === normalize(code);
    })[0];
    highlightSelectedWua(selectedFeature && selectedFeature.geometry);
    setRouteNote("Reading the canal network...");
    return routeFor(code).then(function (r) {
      if (mine !== routeSeq) { return; }
      var w = byCode[normalize(code)];
      var feat = selectedFeature || (features || []).find(function (f) { return normalize(attr(f.attributes, KEY_FIELD)) === normalize(code); });
      highlightSelectedWua(feat && feat.geometry);
      setRouteNote(routeText(w, r));
      lastRoute = { code: code, names: r.status === "route" ? (r.names || []) : [], connected: r.status === "route" };
      renderPathBox();
      window.dispatchEvent(new CustomEvent("sinch-map-route", { detail: {
        code: code, names: r.status === "route" ? (r.names || []) : [],
        canals: r.status === "route" ? (r.names || []) : [],
        connected: r.status === "route", dam: current && current.damId,
        extent: r.status === "route" && feat?.geometry?.extent ? extentFrom(boundsOf(feat.geometry.extent, r.branches?.length ? r.branches : r.routes)) : null
      } }));
      if (r.status === "unavailable" || r.status === "none") { return; }
      return ensureNetwork().then(function (n) {
        if (mine !== routeSeq) { return; }
        var flows = (r.branches && r.branches.length) ? r.branches : r.routes;
        if (r.status === "route" && flows.length) {
          // Keep the full source-to-WUA frame for the entire animation.
          anim.routes = prepRoutes(flows);
          anim.maxLen = anim.routes.reduce(function (m, rt) { return Math.max(m, (rt.start || 0) + rt.total); }, 0);
          var entries = prepRoutes(r.routes);
          anim.entryLen = entries.length ? entries.reduce(function (m, rt) { return Math.max(m, rt.total); }, 0) : anim.maxLen;
          anim.dist = 0;                                                                // autoplay begins once this geometry route is ready
          if (feat && feat.geometry.extent) {
            var ext = feat.geometry.extent;
            anim.focus = ext.expand ? ext.expand(1.4) : ext;
            anim.overview = extentFrom(boundsOf(ext, flows));                        // the journey from the RBC start to the WUA
          }
          setRouteButtons(anim.routes.length > 0);
          /* Selecting a WUA starts its geometry-backed route animation immediately.
             The manual Play all cycles control still controls cycle-by-cycle playback. */
          if (andGo) { playRoute(); }
        }
      });
    }).catch(function (err) {
      if (mine !== routeSeq) { return; }
      console.error("Release path failed:", err);
      setRouteNote("The canal network could not be read from the GIS service (" + err.message + "). No route is shown.");
    });
  }
  var routeSeq = 0;


  /* ---- all WUAs of the cycle: static path (dam -> WUA boundary) + one quick pulse of water along each path ---- */
  var PULSE_MS = 2400;
  var pulse = { routes: [], t0: 0, raf: 0, graphics: [] };

  function stopPulse() {
    if (pulse.raf) { cancelAnimationFrame(pulse.raf); pulse.raf = 0; }
    if (pathsLayer) { pulse.graphics.forEach(function (g) { pathsLayer.remove(g); }); }
    pulse.graphics = []; pulse.routes = [];
  }

  function startPulse(lists) {
    stopPulse();
    pulse.routes = prepRoutes(lists);
    if (!pulse.routes.length) { return; }
    pulse.t0 = performance.now();
    var step = function (now) {
      var f = Math.min(1, (now - pulse.t0) / (PULSE_MS / speed()));
      pulse.graphics.forEach(function (g) { pathsLayer.remove(g); });
      var trail = [], heads = [];
      pulse.routes.forEach(function (rt) {
        var p = pointAt(rt, rt.total * f), part = rt.coords.slice(0, p.i);
        part.push([p.x, p.y]);
        if (part.length > 1) { trail.push(part); }
        if (f < 1) { heads.push([p.x, p.y]); }
      });
      var gs = [];
      if (trail.length) { gs.push(multiLine(trail, [0, 200, 255, 0.25], 9), multiLine(trail, [0, 190, 255, 0.95], 3.5)); }
      if (heads.length) { gs.push(multiPoint(heads, 14, [0, 200, 255, 0.45]), multiPoint(heads, 7, [255, 255, 255, 1], { color: [0, 120, 200, 1], width: 1.5 })); }
      pulse.graphics = gs; pathsLayer.addMany(gs);
      pulse.raf = f < 1 ? requestAnimationFrame(step) : 0;
    };
    pulse.raf = requestAnimationFrame(step);
  }

  /* Release paths of every WUA that has water scheduled in the selected cycle (each ends at the WUA boundary). */
  function drawPaths(animate) {
    stopPulse();
    pathsLayer.removeAll();
    if (!current || card.hidden || !$("relPaths").checked) { return Promise.resolve(); }
    var mine = seq, codes = Object.keys(byCode).filter(function (c) { var w = byCode[c]; return w.selected && w["final"] > 0 && codeVisible(c); });
    if (!codes.length) { return Promise.resolve(); }
    return Promise.all(codes.map(function (c) { return routeFor(c); })).then(function (rs) {
      if (mine !== seq) { return; }
      pathsLayer.removeAll();
      var lists = [];
      rs.forEach(function (r) {
        if (r.status === "route") { r.routes.forEach(function (coords) { lists.push(coords); }); }
      });
      if (lists.length) { pathsLayer.add(multiLine(lists, [30, 110, 220, 1], 3)); if (animate) { startPulse(lists); } }
      $("relMapNote").textContent = lists.length ? "" : "No connected release path could be established from the canal data for the WUAs in this cycle.";
    }).catch(function (err) {
      console.warn("Release paths not available:", err.message);
      $("relMapNote").textContent = "Release paths could not be read from the canal data.";
    });
  }

  /* ------------------------------------------------------------ WUA list + cycle sequence + playback */
  function fillWuaList() {
    var sel = $("relWua"), keep = sel.value;
    sel.innerHTML = '<option value="">Select a WUA</option>';
    wuaDirectory
      .slice()
      .sort(function (a, b) {
        var ar = byCode[normalize(a.code)], br = byCode[normalize(b.code)];
        return ((br && br.selected && br["final"] > 0) - (ar && ar.selected && ar["final"] > 0)) ||
          String(a.name).localeCompare(String(b.name));
      })
      .forEach(function (w) {
        var row = byCode[normalize(w.code)];
        var o = document.createElement("option"); o.value = normalize(w.code);
        o.textContent = w.name + " (" + w.code + ")" +
          (row ? (row.selected && row["final"] > 0 ? "" : " - not scheduled") : (current ? " - no data in this cycle" : ""));
        sel.appendChild(o);
      });
    if (keep && wuaDirectory.some(function (w) { return normalize(w.code) === keep; })) { sel.value = keep; }
  }

  function group() {                                                     // cycles of one season / year, in order
    var season = $("relSeason").value, year = Number($("relYear").value);
    return cycles.filter(function (c) { return c.year === year && c.season === season; })
                 .sort(function (a, b) { return a.no - b.no; });
  }

  function position() {
    var g = group(), idx = -1;
    g.forEach(function (c, i) { if (current && c.id === current.id) { idx = i; } });
    return { list: g, idx: idx };
  }

  function updateSeq() {
    var p = position();
    $("relSeq").textContent = "";
    $("relSeq").hidden = true;
    $("relProgress").max = Math.max(1, p.list.length);
    $("relProgress").value = p.idx + 1;
    if (!cyclePlaying) { $("relPlay").disabled = !p.list.length; }
  }

  function stopPlay(msg) {
    cyclePlaying = false;
    $("relPlay").disabled = false; $("relPause").disabled = true;
    if (msg) { $("relMapNote").textContent = msg; }
    updateSeq();
  }
  async function play() {
    if (cyclePlaying) return;
    var code = $("relWua").value;
    if (!code) { $("relMapNote").textContent = "Select a WUA to play its route."; return; }
    if (!current) return;
    cyclePlaying = true;
    $("relMapNote").textContent = "";
    $("relPlay").disabled = true;
    $("relPause").disabled = false;
    var feature = (features || []).find(function (f) { return normalize(attr(f.attributes, KEY_FIELD)) === code; });
    if (feature) api.inspectWua(feature, true);
    emitHistory();
    if (lastRoute.code === code && anim.routes.length) {
      if (!anim.playing) { playRoute(); }
      return;
    }
    var loading = showRoute(code, true, false);
    var request = routeSeq;
    await loading;
    if (request === routeSeq && cyclePlaying && !anim.playing) stopPlay($("relRouteNote").textContent || "No connected route is available.");
  }

  function afterCycleChange() {
    var chosen = $("relWua").value;
    stopPlay("");
    drawPaths(false);
    if (chosen && byCode[chosen]) { showRoute(chosen, true); } else { showRoute("", false); }
  }

  function wireControls() {
    pathsLayer = new GraphicsLayer({ title: "Release paths", listMode: "hide" });
    routeLayer = new GraphicsLayer({ title: "Selected release route", listMode: "hide" });
    selectedWuaLayer = new GraphicsLayer({ title: "Selected WUA", listMode: "hide" });
    api.view.map.add(pathsLayer, 2);
    api.view.map.add(routeLayer, 3);
    api.view.map.add(selectedWuaLayer);
    $("relPlay").addEventListener("click", play);
    $("relPause").addEventListener("click", function () { stopPlay(""); pauseRoute(); });

    $("relPaths").addEventListener("change", function () { drawPaths(); });
    $("relWua").addEventListener("change", function () {
      var code = this.value;
      if (code && !byCode[code]) {
        stopPlay("No release data is available for this WUA in the selected cycle.");
        clearRoutes();
        renderPathBox();
        return;
      }
      showRoute(code, true, true);
      var feature = (features || []).find(function (f) { return normalize(attr(f.attributes, KEY_FIELD)) === code; });
      if (feature) api.inspectWua(feature, true);
      emitHistory();
    });
    $("relRoutePlay").addEventListener("click", function () {
      playRoute();
      var code = $("relWua").value;
      var feature = (features || []).find(function (f) { return normalize(attr(f.attributes, KEY_FIELD)) === code; });
      if (feature) api.inspectWua(feature, true);
      emitHistory();
    });
    $("relRoutePause").addEventListener("click", pauseRoute);
    $("relMapSel").addEventListener("change", function () { stopPlay(""); });
  }

  /* ------------------------------------------------------------ start */
  function label(c) {
    return c.season + " " + c.year + " · Cycle " + c.no + " (" + (STATUS[c.status] || c.status) + ")";
  }

  var historyCache = {};
  var emitting = false, pendingCode = null;
  function dispatchWua(detail) {
    emitting = true;
    var scoped = Object.assign({}, detail, current ? { season: current.season, seasonYear: current.year } : {});
    try { window.dispatchEvent(new CustomEvent("sinch-map-wua", { detail: scoped })); } finally { emitting = false; }
  }
  function emitHistory(codeArg, background) {
    var code = normalize(codeArg || $("relWua").value), chosen = byCode[code];
    if (!code || !chosen) return;
    dispatchWua(chosen);
    window.dispatchEvent(new CustomEvent("sinch-map-history", { detail: {
      code: code,
      background: !!background,
      records: Promise.all(group().map(function (cycle) {
        var key = cycle.id;
        if (!historyCache[key]) historyCache[key] = getJson(ctx + "/gis/release-map?cycleId=" + encodeURIComponent(key))
          .catch(function (error) { delete historyCache[key]; throw error; });
        return historyCache[key];
      })).then(function (payloads) {
        return payloads.flatMap(function (payload) {
          var entry = payload.wuas.find(function (e) { return normalize(e.code) === normalize(code); });
          return entry ? [{ cycle: payload.cycle, entry: entry }] : [];
        });
      })
    } }));
  }
  function setOptions(node, values) {
    node.replaceChildren();
    values.forEach(function (value) { node.add(new Option(value, value)); });
  }
  function yearChoices() {
    var top = new Date().getFullYear() + 1, out = [];
    cycles.forEach(function (cycle) { top = Math.max(top, Number(cycle.year) || 0); });
    for (var y = top; y >= 2000; y--) out.push(y);
    return out;
  }
  /* The history of the clicked WUA is available even when the animation card is closed (nothing is drawn). */
  function quietLoad() {
    if (current || !cycles.length || !$("relSeason") || !$("relYear")) { return; }
    if (!group().length) {
      var last = cycles.slice().sort(function (a, b) { return a.year - b.year || a.id - b.id; }).pop();
      if (last) { $("relSeason").value = last.season; $("relYear").value = String(last.year); }
    }
    var g = group();
    if (g.length) { select(String(g[0].id)); }
  }
  window.addEventListener("sinch-map-wua", function (e) {
    if (emitting || !e.detail || e.detail.code == null) { return; }
    pendingCode = normalize(e.detail.code);
    if (!current) { quietLoad(); return; }
    if (byCode[pendingCode]) { emitHistory(pendingCode, true); }
  });

  function updateChoices(resetYear) {
    stopPlay("");
    window.dispatchEvent(new Event("sinch-map-clear"));
    if (resetYear) {
      setOptions($("relYear"), yearChoices());
    }
    var available = group(), sel = $("relMapSel");
    sel.replaceChildren(new Option("Choose a cycle", ""));
    available.forEach(function (cycle) { sel.add(new Option(label(cycle), cycle.id)); });
    select(available.length ? String(available[0].id) : "");
  }

  function start() {
    var shell = document.querySelector(".map-shell");
    if (!shell) { return; }
    if (api.ids) {                                   // one place to configure layers: LAYERS in map.js
      if (api.ids.wua != null) { WUA_LAYER_ID = api.ids.wua; }
      if (api.ids.canal != null) { CANAL_LAYER_ID = api.ids.canal; }
      if (api.ids.dam && api.ids.dam.length) { DAM_LAYER_IDS = api.ids.dam; }
    }
    if (api.wuaKey) { KEY_FIELD = api.wuaKey; }
    var side = $("sidebar");
    if (side) { side.insertBefore(card, side.firstChild); } else { shell.appendChild(card); }

    layer = new GraphicsLayer({ title: "Release cycle", listMode: "hide" });
    api.pauseReleaseForExport = function () { stopPlay(""); pauseRoute(); };
    api.view.map.add(layer, 1);                       // above the GIS service, below the selected-WUA context

    function showCard(open) {
      if (open) {
        document.querySelectorAll(".map-stage .panel.open").forEach(panel => panel.classList.remove("open"));
        document.querySelectorAll(".toolbar .tool.active").forEach(tool => tool.classList.remove("active"));
        $("mapQuickWua").hidden = true;
        $("wuaInfoPanel").hidden = true;
        document.querySelector(".map-extra-tools").open = false;
      }
      card.hidden = !open;
      if (open) { ensureNetwork().catch(function () { /* Retry when a route is requested. */ }); }
      $("mapPlayback").setAttribute("aria-expanded", String(open));
      if (!open) {
        stopPlay(""); pauseRoute();
        clearRoutes();                                   // route, water front and ripples
        if (layer) { layer.removeAll(); }                // the cycle colours on the WUAs
        if (pathsLayer) { pathsLayer.removeAll(); }
        if (api.clearHighlight) { api.clearHighlight(); }
        lastRoute = { code: null, names: [], connected: false };
        renderPathBox();
        $("relLegendBox").hidden = true; $("relPathBox").hidden = true;
        $("relLegendBtn").setAttribute("aria-expanded", "false"); $("relPathBtn").setAttribute("aria-expanded", "false");
      }
      if (open && cycles.length && !current) updateChoices(false);
      else if (open && current) { paint(); afterCycleChange(); }       // reopened: draw the selected cycle again
    }
    $("mapPlayback").addEventListener("click", function () { showCard(card.hidden); });
    $("relMapToggle").addEventListener("click", function () { showCard(false); });
    function toggleBox(btn, box, other, otherBtn) {
      var show = $(box).hidden;
      $(box).hidden = !show; $(btn).setAttribute("aria-expanded", String(show));
      if (show) { $(other).hidden = true; $(otherBtn).setAttribute("aria-expanded", "false"); }
    }
    $("relLegendBtn").addEventListener("click", function () { buildLegendBox(lastCounts); toggleBox("relLegendBtn", "relLegendBox", "relPathBox", "relPathBtn"); });
    $("relPathBtn").addEventListener("click", function () { renderPathBox(); toggleBox("relPathBtn", "relPathBox", "relLegendBox", "relLegendBtn"); });
    $("relSeason").addEventListener("change", function () { updateChoices(true); });
    $("relYear").addEventListener("change", function () { updateChoices(false); });
    $("relMapSel").addEventListener("change", function () { select(this.value); });
    wireControls();
    window.addEventListener("gis-filter-change", function () { if (current && !card.hidden) { paint(); drawPaths(false); } });

    var panel = $("wuaInfoBody");
    if (panel) { panelObserver.observe(panel, { childList: true }); }
    var sub = $("wuaInfoSub");
    if (sub) { new MutationObserver(function () { if (current) { refreshPanel(); } }).observe(sub, { childList: true, characterData: true, subtree: true }); }

    setOptions($("relSeason"), ["Kharif", "Rabi", "Summer"]);
    fillWuaList();
    getJson(ctx + "/gis/release-map?list=wuas").then(function (d) {
      wuaDirectory = d.wuas || [];
      fillWuaList();
    }).catch(function (e) { console.warn("WUA names are not available on the map:", e.message); });
    getJson(ctx + "/gis/release-map").then(function (d) {
      cycles = d.cycles || [];
      fillWuaList();
      if (!cycles.length) { $("relMapNote").textContent = "No release cycles are available."; return; }
      setOptions($("relYear"), yearChoices());
      if (!card.hidden) updateChoices(false);
    }).catch(function (e) { console.warn("Release cycles not available on the map:", e.message); });
  }

  // map.js publishes window.SinchMap once the view exists
  var tries = 0, timer = setInterval(function () {
    if (window.SinchMap && window.SinchMap.view && window.SinchMap.service) {
      clearInterval(timer); api = window.SinchMap; start();
    } else if (++tries > 100) {
      clearInterval(timer);
      console.warn("Release cycle map view not started: add  window.SinchMap = { view: view, service: service };  to map.js.");
    }
  }, 200);

  function go(step) {                                   // previous / next cycle of the selected season and year
    var p = position(), target = p.list[p.idx + step];
    if (target) { select(String(target.id)); }
  }

  window.SinchRelease = { select: select, play: play, next: function () { go(1); }, previous: function () { go(-1); }, cycles: function () { return cycles; } };
});
