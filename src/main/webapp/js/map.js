/* Map page. Uses the mentor service exactly as given. */
require([
  "esri/Map", "esri/views/MapView", "esri/layers/MapImageLayer", "esri/rest/identify",
  "esri/rest/support/IdentifyParameters", "esri/rest/query", "esri/widgets/Legend",
  "esri/widgets/ScaleBar", "esri/Graphic", "esri/request", "esri/layers/GraphicsLayer", "esri/geometry/geometryEngine"
], function (Map, MapView, MapImageLayer, identify, IdentifyParameters, query, Legend, ScaleBar, Graphic, esriRequest, GraphicsLayer, geometryEngine) {

  document.documentElement.setAttribute("data-map-js", "5");
  if (window.console) { console.info("Map UI: map.js v5"); }
  var SERVICE_URL = document.body.getAttribute("data-map-service") || "";
  if (!SERVICE_URL) {
    var message = document.getElementById("status");
    message.textContent = "The GIS map service is not configured.";
    message.className = "status show err";
    return;
  }

  /* Field used to link a GIS WUA feature to the PostgreSQL wua table.
     Change to "Uni_WUA_Code" if that is the one that matches the database. */
  var WUA_KEY_FIELD = "WUA_Code";

  /* id = sublayer id in the GIS service. To add another service layer (for example
     canal outlets or aqueducts) add one line here - it then appears in the Layers
     panel, the Filter panel and click-to-identify automatically. */
  var LAYERS = [
    { id: 1, title: "Dam Location" },
    { id: 2, title: "Dam Bund" },
    { id: 3, title: "Dam Wall" },
    { id: 5, title: "Canal Network" },
    { id: 6, title: "WUA Boundary" },
    { id: 9, title: "Village Boundary" }
  ];

  /* Canal features shown around a selected WUA. */
  var NEARBY_LAYERS = [
    { id: 5, title: "Canal Network", color: [30, 136, 229] }
  ];

  /* Which layer wins when several features are under the click (lower = first). */
  var PRIORITY = {
    "Dam Location": 1, "Canal Network": 2, "Dam Wall": 3,
    "Dam Bund": 4, "WUA Boundary": 5, "Village Boundary": 6
  };

  var BASEMAPS = [
    { id: "streets-relief-vector", title: "Streets (relief)" },
    { id: "streets-vector", title: "Streets" },
    { id: "streets-navigation-vector", title: "Navigation" },
    { id: "topo-vector", title: "Topographic" },
    { id: "satellite", title: "Satellite" },
    { id: "hybrid", title: "Satellite with labels" },
    { id: "osm", title: "OpenStreetMap" },
    { id: "gray-vector", title: "Light gray" },
    { id: "dark-gray-vector", title: "Dark gray" },
    { id: "streets-night-vector", title: "Streets night" },
    { id: "terrain", title: "Terrain" },
    { id: "oceans", title: "Oceans" },
    { id: "national-geographic", title: "National Geographic" }
  ];

  var $ = function (id) { return document.getElementById(id); };
  var noop = function () {};

  /* Who is looking at the map: WRD and admin may open every feature; a WUA user only its own WUA. */
  var USER_ROLE = String(document.body.getAttribute("data-role") || "").toLowerCase();
  var OWN_WUA = String(document.body.getAttribute("data-own-wua") || "");
  var IS_WUA_USER = USER_ROLE === "wua";

  function status(msg, isErr) {
    var s = $("status");
    s.textContent = msg;
    s.className = "status show" + (isErr ? " err" : "");
    clearTimeout(status.t);
    status.t = setTimeout(function () { s.className = "status"; }, 4000);
  }

  function esc(v) {
    return String(v).replace(/[&<>"']/g, function (c) {
      return ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c];
    });
  }

  /* GIS may return the code as 500000017602 or "500000017602.0" - make both match the DB. */
  function normalizeCode(v) {
    var t = String(v).trim();
    return /^\d+\.0+$/.test(t) ? t.replace(/\.0+$/, "") : t;
  }

  /* Case-insensitive attribute lookup */
  function getAttr(attrs, name) {
    var k = Object.keys(attrs || {}).filter(function (x) {
      return x.toLowerCase() === name.toLowerCase();
    })[0];
    return k ? attrs[k] : null;
  }

  /* =========================================================
     WUA APPLICATION INFORMATION (database, via /gis/wua-info)
     ========================================================= */

  var loadSeq = 0;
  var NA = "Not available";

  function val(v, suffix) {
    return (v === null || v === undefined || v === "") ? NA : esc(v) + (suffix || "");
  }

  function fmtDate(v) {
    if (v === null || v === undefined || v === "") { return NA; }
    var t = String(v).replace(" ", "T").replace(/(\.\d{3})\d+/, "$1");
    var d = new Date(t);
    if (isNaN(d.getTime())) { return esc(v); }
    return esc(d.toLocaleString("en-GB", {
      day: "2-digit", month: "short", year: "numeric",
      hour: "2-digit", minute: "2-digit", hour12: true
    }));
  }

  function chip(label, html, wide) {
    return '<div class="wua-chip' + (wide ? ' span2' : '') + '"><span>' + esc(label) +
           '</span><strong>' + html + '</strong></div>';
  }

  function rf(label, html, wide) {
    return '<div class="req-field' + (wide ? ' wide' : '') + '"><span>' + esc(label) +
           '</span><strong>' + html + '</strong></div>';
  }

  function statusClass(s) {
    s = String(s || "").toUpperCase();
    if (s.indexOf("ALLOCATED") > -1) { return "ok"; }
    if (s === "REJECTED") { return "bad"; }
    return "";
  }

  var ICON_EXPAND =
    '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"></path></svg>';
  var ICON_SHRINK =
    '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5"></path></svg>';

  function setWuaExpanded(on) {
    var p = $("wuaInfoPanel"), b = $("wuaInfoExpand");
    if (!p || !b) { return; }
    p.classList.toggle("expanded", on);
    b.innerHTML = on ? ICON_SHRINK : ICON_EXPAND;
    b.title = on ? "Shrink" : "Enlarge";
    b.setAttribute("aria-label", b.title);
  }

  /* Removes the orange highlight and the small pop-up, whatever panel was showing the feature. */
  function clearHighlight() {
    if (hl) { view.graphics.remove(hl); hl = null; }
    if (selectedExtentLayer) { selectedExtentLayer.removeAll(); }
    var quick = $("mapQuickWua");
    if (quick) { quick.hidden = true; }
    try { view.closePopup(); } catch (e) { /* no pop-up open */ }
  }

  function hideWuaInfo() {
    loadSeq++;                       /* ignore any response still in flight */
    nearbySeq++;
    nearbyOpen = false;
    wuaSel = { code: null, geometry: null, results: null };
    if (nearbyLayer) { nearbyLayer.removeAll(); }
    if (hl) { view.graphics.remove(hl); hl = null; }
    var p = $("wuaInfoPanel");
    if (p) { p.hidden = true; }
    $("mapQuickWua").hidden = true;
    window.dispatchEvent(new Event("sinch-map-clear"));
    setWuaExpanded(false);
  }

  /* Active entitlement for the request's season, latest year first. */
  function entitlementFor(ents, season, seasonYear) {
    var pool = ents.filter(function (e) { return e.active === true; });
    if (season) {
      pool = pool.filter(function (e) {
        return String(e.season).toLowerCase() === String(season).toLowerCase();
      });
    }
    if (seasonYear != null) pool = pool.filter(function (e) { return Number(e.seasonYear) === Number(seasonYear); });
    pool.sort(function (a, b) { return Number(b.seasonYear) - Number(a.seasonYear); });
    return pool[0] || null;
  }

  /* ---- WUA side panel: four tabs (Release / Details / Requests / Canals) -------------------- */

  var wpTab = "details";

  function setTab(name) {
    wpTab = name;
    document.querySelectorAll("#wuaInfoBody .wp-tab").forEach(function (t) {
      var on = t.getAttribute("data-tab") === name;
      t.classList.toggle("on", on);
      t.setAttribute("aria-selected", on ? "true" : "false");
    });
    document.querySelectorAll("#wuaInfoBody .wp-pane").forEach(function (p) {
      p.hidden = p.getAttribute("data-pane") !== name;
    });
    if (name === "canals") {                       /* load the canals and structures the first time the tab is shown */
      var d = $("nbDetails");
      if (d && !d.open) { d.open = true; }
    }
  }

  function prettyStatus(s) {
    s = String(s || "").replace(/_/g, " ").toLowerCase();
    return s.charAt(0).toUpperCase() + s.slice(1);
  }

  function kvRow(label, html) { return "<tr><th>" + esc(label) + "</th><td>" + html + "</td></tr>"; }

  /* GIS attributes of the WUA polygon, read on demand (so a WUA click no longer needs a pop-up). */
  var aliasCache = {};
  function layerAliases(id) {
    if (!aliasCache[id]) {
      aliasCache[id] = esriRequest(SERVICE_URL + "/" + id, { query: { f: "json" }, responseType: "json" })
        .then(function (r) {
          var m = {};
          (r.data.fields || []).forEach(function (f) { m[f.name] = f.alias || f.name; });
          return m;
        })
        .catch(function () { return {}; });
    }
    return aliasCache[id];
  }

  function loadWuaAttrs(code) {
    var id = layerIdByTitle("WUA Boundary");
    if (id === null) { return Promise.resolve(null); }
    var safe = String(code).replace(/'/g, "''");
    return Promise.all([
      query.executeQueryJSON(SERVICE_URL + "/" + id, {
        where: WUA_KEY_FIELD + " = '" + safe + "'", outFields: ["*"], returnGeometry: false
      }).then(function (r) { return r.features && r.features[0] ? r.features[0].attributes : null; }),
      layerAliases(id)
    ]).then(function (x) { return x[0] ? { attrs: x[0], aliases: x[1] } : null; });
  }

  /* Each field is shown as a small label with its value underneath, so long (Marathi) names never squeeze the value. */
  function renderAttrs(info) {
    if (!info) { return '<div class="wp-hint">No GIS attributes were found for this WUA.</div>'; }
    var rows = [];
    Object.keys(info.attrs).forEach(function (k) {
      var v = info.attrs[k];
      if (!hasVal(v) || SKIP_KEY.test(k)) { return; }
      var a = info.aliases[k], label = a && a !== k ? a : k.replace(/_/g, " ");
      var row = '<div class="wp-attr"><span>' + esc(label) + "</span><strong>" + esc(v) + "</strong></div>";
      rows.push(row);
    });
    return '<div class="wp-attrs">' + rows.join("") + "</div>";
  }

  function loadWuaInformation(wuaCode) {
    var panel = $("wuaInfoPanel");
    var subtitle = $("wuaInfoSub");
    var body = $("wuaInfoBody");
    var title = $("wuaInfoTitle");

    if (!panel || !subtitle || !body) {
      console.error("WUA information panel elements were not found.");
      return;
    }

    var seq = ++loadSeq;
    var ctx = document.body.getAttribute("data-ctx") || "";

    panel.hidden = true;
    if (title) { title.textContent = "WUA Information"; }
    subtitle.textContent = "WUA Code: " + String(wuaCode);
    body.innerHTML = '<div class="wp-pane"><div class="wua-empty">Loading WUA information...</div></div>';


    fetch(ctx + "/gis/wua-info?wuaCode=" + encodeURIComponent(String(wuaCode)), {
      method: "GET",
      credentials: "same-origin",
      headers: { "Accept": "application/json" }
    })
    .then(function (r) {
      if (r.status === 401) {
        window.top.location.replace(ctx + "/index.jsp?expired=1");
        throw new Error("session-expired");
      }
      if (r.status === 403) {
        var denied = new Error("This WUA belongs to another association. Your account can only view the information of its own WUA.");
        denied.kind = "restricted";
        throw denied;
      }
      if (r.status === 404) {
        var missing = new Error("WUA " + wuaCode + " has no record in the application database.");
        missing.kind = "missing";
        throw missing;
      }
      if (!r.ok) throw new Error("Server error (HTTP " + r.status + ").");
      return r.json();
    })
    .then(function (data) {
      if (seq !== loadSeq) { return; }

      var wua = data.wua || {};
      var ents = Array.isArray(data.entitlements) ? data.entitlements : [];
      var reqs = Array.isArray(data.requests) ? data.requests.slice() : [];

      reqs.sort(function (a, b) {
        var x = Date.parse(a.submittedAt), y = Date.parse(b.submittedAt);
        return (isNaN(x) || isNaN(y)) ? 0 : y - x;
      });

      var latest = reqs[0] || null;
      var place = [wua.village, wua.taluka].filter(function (v) { return v; }).join(", ");

      if (title) { title.textContent = wua.wuaName || "WUA Information"; }
      subtitle.textContent = "WUA Code: " + (wua.wuaCode || wuaCode) + (place ? " \u2022 " + place : "");

      /* ---- Details tab ---- */
      var ent = entitlementFor(ents, latest ? latest.season : null, latest ? latest.supplyYear : null);
      var detailsEvent = { code: String(wua.wuaCode || wuaCode), name: wua.wuaName || "WUA " + wuaCode,
        village: wua.village, taluka: wua.taluka, area: wua.areaHa, entitlement: ent ? ent.entitlementMcm : null };
      window.dispatchEvent(new CustomEvent("sinch-map-wua", { detail: detailsEvent }));
      var requested = reqs.reduce(function (sum, row) { return sum + Number(row.waterDemandMcm || 0); }, 0);
      var periodLabel = ent ? ent.season + " " + ent.seasonYear : latest ? latest.season + " " + (latest.supplyYear || "") : "selected period";
      var approvedPeriod = reqs.reduce(function (sum, row) {
        return String(row.season || "").toLowerCase() === String(ent ? ent.season : latest && latest.season || "").toLowerCase()
          && Number(row.supplyYear) === Number(ent ? ent.seasonYear : latest && latest.supplyYear)
          ? sum + Number(row.approvedMcm || 0) : sum;
      }, 0);
      var metrics = $("mapQuickMetrics");
      if (lastFeatureIsWua) metrics.replaceChildren();
      [["Entitlement" + (ent ? " (" + ent.season + " " + ent.seasonYear + ")" : ""), ent && ent.entitlementMcm],
       ["Approved (" + periodLabel + ")", approvedPeriod],
       ["Requested (all seasons)", requested], ["Approved (all seasons)", data.approvedMcm],
       ["Released (all seasons)", data.actualReleasedMcm]].forEach(function (item) {
        var dt = document.createElement("dt"), dd = document.createElement("dd");
        dt.textContent = item[0];
        dd.textContent = item[1] == null ? "Unavailable" : Number(item[1]).toFixed(3) + " MCM";
        if (lastFeatureIsWua) metrics.append(dt, dd);
      });
      window.dispatchEvent(new CustomEvent("sinch-map-requests", { detail: { code: detailsEvent.code, requests: reqs } }));
      var details = '<table class="wp-kv">' +
        kvRow("Village", val(wua.village)) +
        kvRow("Taluka", val(wua.taluka)) +
        kvRow("Command area", val(wua.areaHa, " ha")) +
        kvRow("Entitlement", ent ? val(ent.entitlementMcm) + " " + esc(ent.unit || "MCM") : NA) +
        kvRow("Approved (" + periodLabel + ")", val(approvedPeriod.toFixed(3), " MCM")) +
        kvRow("Approved (all seasons)", val(data.approvedMcm, " MCM")) +
        kvRow("Entitlement season", ent ? val(ent.season + " " + ent.seasonYear) : NA) +
        '</table><details class="wp-more" id="wpAttrs"><summary>GIS attributes</summary>' +
        '<div id="wpAttrBody"></div></details>';



      body.innerHTML =
        '<div class="wp-tabs" role="tablist">' +
        '<button type="button" class="wp-tab" role="tab" data-tab="details">More info</button>' +
        '<button type="button" class="wp-tab" role="tab" data-tab="canals" id="wpTabCanals">Canals</button></div>' +
        '<div class="wp-pane" data-pane="details" hidden>' + details + "</div>" +
        '<div class="wp-pane" data-pane="canals" hidden><div id="wuaNearby"></div></div>';

      body.querySelectorAll(".wp-tab").forEach(function (t) {
        t.addEventListener("click", function () { setTab(t.getAttribute("data-tab")); });
      });
      var attrBox = $("wpAttrs");
      if (attrBox) {
        attrBox.addEventListener("toggle", function () {
          if (!attrBox.open || attrBox.getAttribute("data-loaded")) { return; }
          attrBox.setAttribute("data-loaded", "1");
          loadWuaAttrs(wuaCode).then(function (a) { if (seq === loadSeq) $("wpAttrBody").innerHTML = renderAttrs(a); })
            .catch(function () { if (seq === loadSeq) $("wpAttrBody").innerHTML = '<div class="wp-hint">The GIS attributes could not be loaded.</div>'; });
        });
      }
      renderNearby();
      setTab(wpTab);
    })
    .catch(function (err) {
      if (seq !== loadSeq || err.message === "session-expired") { return; }
      $("mapQuickMetrics").textContent = err.kind === "restricted" ? "Water records are private to this WUA." : "Water records unavailable.";
      var heading = err.kind === "restricted" ? "WUA information is restricted"
                  : err.kind === "missing"    ? "No application record"
                  : "Unable to load WUA information.";
      body.innerHTML = '<div class="wp-pane"><div class="wua-empty"><strong>' + heading + '</strong>' +
                       '<div style="margin-top:5px">' + esc(err.message) + '</div></div>' +
                       '<div id="wuaNearby"></div></div>';
      var gisAttributes = document.createElement("div");
      body.prepend(gisAttributes);
      loadWuaAttrs(wuaCode).then(function (info) {
        if (seq === loadSeq) gisAttributes.innerHTML = '<h4>GIS attributes</h4>' + renderAttrs(info);
      }).catch(noop);
      renderNearby();
    });
  }

  /* =========================================================
     MAP + SERVICE
     ========================================================= */

  /* The sublayers are NOT redefined here. Passing a sublayer list made the ArcGIS API ask the server for a
     custom ("dynamic layers") drawing, which some services answer with a blank picture. Without it the API
     uses the service's own layers and drawing, and the layers are switched on after the service has loaded. */
  var service = new MapImageLayer({
    url: SERVICE_URL,
    title: "Gosikhurd National Project"
  });

  var autoBasemap = true;

  function themeBasemap() { return "topo-vector"; }

  var currentBase = themeBasemap();
  var INITIAL_MAP_SCALE = 150000; // Approximately a 5 km metric scale bar on the initial desktop view.

  /* Draws the selected WUA outline + the canals / structures found around it. */
  var nearbyLayer = new GraphicsLayer({ title: "Selected WUA context", listMode: "hide" });
  var selectedExtentLayer = new GraphicsLayer({ title: "Selected map feature", listMode: "hide" });

  var map = new Map({ basemap: currentBase, layers: [service, nearbyLayer, selectedExtentLayer] });

  var view = new MapView({
    container: "viewDiv",
    map: map,
    scale: INITIAL_MAP_SCALE,
    ui: { components: ["attribution"] },
    popup: {
      dockEnabled: false,
      collapseEnabled: false,
      dockOptions: { buttonEnabled: true, breakpoint: false, position: "top-right" }
    },
    constraints: { snapToZoom: false }
  });

  /* Share the main map objects with map-release.js.
     The release-cycle script waits for this exact global name. */
  function layerIdByTitle(title) {
    for (var i = 0; i < LAYERS.length; i++) { if (LAYERS[i].title === title) { return LAYERS[i].id; } }
    return null;
  }

  window.SinchMap = {
    view: view,
    service: service,
    wuaKey: WUA_KEY_FIELD,
    filters: { taluka: "" },
    ids: {
      wua: layerIdByTitle("WUA Boundary"),
      canal: layerIdByTitle("Canal Network"),
      dam: [layerIdByTitle("Dam Location"), layerIdByTitle("Dam Bund"), layerIdByTitle("Dam Wall")].filter(function (x) { return x !== null; })
    },
    getIdentifiedFeatures: function (layerId) {
      var found = identifiedGeometryByLayer[Number(layerId)] || {};
      return Object.keys(found).map(function (id) { return found[id]; });
    },
    getIdentifiedCanalFeatures: function () {
      return this.getIdentifiedFeatures(layerIdByTitle("Canal Network"));
    },
    getWuaGeometry: function (code) {
      return selectedWuaGeometry[normalizeCode(code)] || null;
    }
  };

  window.SinchMap.role = USER_ROLE;
  window.SinchMap.ownWua = OWN_WUA;
  /* quiet = select the WUA (records, release history) without the pop-up or highlight that would hide the animation */
  window.SinchMap.inspectWua = function (feature, quiet) {
    if (feature && feature.geometry) showFeature("WUA Boundary", feature, anchorFor(feature.geometry), 1, { quiet: !!quiet });
  };
  window.SinchMap.clearSelection = function () { hideWuaInfo(); clearHighlight(); };
  window.SinchMap.clearHighlight = function () { clearHighlight(); };
  function shortWuaName(attrs, code) {
    var name = getAttr(attrs, "WUA_Name_Eng") || getAttr(attrs, "WUA_Name") || "WUA";
    return String(name).replace(/\s+(?:Water User Association|Pani Vapar Sanstha|WUA)\s*$/i, "").trim() || "WUA";
  }

  var lastFeatureIsWua = false;
  function revealWuaDetails() {
    if (!lastFeatureIsWua && $("mapFeatureRows").children.length) { $("mapQuickWua").hidden = true; openPanel("mapFeatureAttributes"); return; }
    if (!wuaSel.code) { status("Select a WUA boundary first."); return; }
    document.querySelectorAll(".map-stage .panel.open").forEach(function (panel) { panel.classList.remove("open"); });
    document.querySelectorAll(".toolbar .tool.active").forEach(function (tool) { tool.classList.remove("active"); });
    $("wuaInfoPanel").hidden = false;
    setTab("details");
    $("mapQuickWua").hidden = true;
    $("wuaInfoBody").querySelector(".wp-tab")?.focus({ preventScroll: true });
  }
  if ($("mapMoreInfo")) { $("mapMoreInfo").addEventListener("click", revealWuaDetails); }
  $("mapQuickMore").addEventListener("click", revealWuaDetails);
  $("mapWuaDetails").addEventListener("click", function () {
    $("mapQuickWua").hidden = true;
    if (!wuaSel.code) return;
    document.querySelectorAll(".map-stage .panel.open").forEach(function (panel) { panel.classList.remove("open"); });
    $("wuaInfoPanel").hidden = false;
  });
  $("mapQuickClose").addEventListener("click", function () { clearHighlight(); });
  $("mapBasemap").addEventListener("click", function () { openPanel("basemapPanel"); });
  $("mapFullscreen").addEventListener("click", function () {
    var task = document.fullscreenElement ? document.exitFullscreen() : document.querySelector(".map-shell").requestFullscreen?.();
    if (task) task.catch(function () { status("Full screen is unavailable.", true); });
  });
  $("mapDownload").addEventListener("click", function () {
    view.takeScreenshot({ format: "png" }).then(function (shot) {
      var link = document.createElement("a");
      link.href = shot.dataUrl; link.download = "SinchAI-map.png"; link.click();
    }).catch(function () { status("Map image could not be captured.", true); });
  });

  var labelsHost = document.createElement("div");
  labelsHost.className = "map-name-boxes";
  labelsHost.setAttribute("aria-hidden", "true");
  $("viewDiv").after(labelsHost);
  Promise.all([service.load(), view.when()]).then(function () {
    var boundary = service.findSublayerById(6);
    if (!boundary) return;
    var frame = 0;
    return query.executeQueryJSON(SERVICE_URL + "/6", {
      where: "1=1", outFields: ["*"], returnGeometry: true, outSpatialReference: view.spatialReference
    }).then(function (result) {
      /* This startup query already fetches WUA polygons for map labels.
         Keep those same geometries so Search can highlight a WUA even if
         its later object-ID query returns attributes only. */
      (result.features || []).forEach(function (feature) {
        if (feature.geometry) { rememberIdentifiedFeature("WUA Boundary", feature, 6); }
      });
      var seen = new Set();
      var features = (result.features || []).slice().sort(function (a, b) {
        return (b.geometry?.extent?.width || 0) * (b.geometry?.extent?.height || 0) -
               (a.geometry?.extent?.width || 0) * (a.geometry?.extent?.height || 0);
      }).filter(function (feature) {
        var code = getAttr(feature.attributes || {}, WUA_KEY_FIELD);
        if (code == null || !feature.geometry?.centroid || seen.has(normalizeCode(code))) return false;
        seen.add(normalizeCode(code));
        return true;
      });
      if (!features.length) return;
      boundary.labelsVisible = false;
      var labels = features.map(function (feature) {
        var code = normalizeCode(getAttr(feature.attributes, WUA_KEY_FIELD));
        var node = document.createElement("span");
        node.textContent = shortWuaName(feature.attributes, code) + " (" + code.padStart(2, "0") + ")";
        labelsHost.append(node);
        return { node: node, feature: feature };
      });
      function drawLabels() {
        frame = 0;
        labelsHost.hidden = !boundary.visible;
        if (!boundary.visible) return;
        var occupied = [];
        var offsets = [0, -24, 24, -48, 48, -72, 72, -96, 96];
        var stage = labelsHost.getBoundingClientRect();
        var obstacles = Array.from(document.querySelectorAll(".map-stage .panel.open,#wuaInfoPanel:not([hidden]),#relMapCard:not([hidden]),#mapQuickWua:not([hidden])"))
          .map(function (panel) {
            var box = panel.getBoundingClientRect();
            return { left:box.left-stage.left, right:box.right-stage.left,
              top:box.top-stage.top, bottom:box.bottom-stage.top };
          });
        labels.forEach(function ({node, feature}) {
          var taluka = window.SinchMap.filters.taluka;
          var pixel = view.toScreen(feature.geometry.centroid);
          node.hidden = !pixel || (taluka && String(getAttr(feature.attributes, "Taluka_Name")) !== taluka) ||
            pixel.x < 0 || pixel.y < 0 || pixel.x > view.width || pixel.y > view.height;
          if (node.hidden) return;
          var half = node.offsetWidth / 2;
          var x = Math.min(view.width - half - 5, Math.max(half + 5, pixel.x));
          var best = null;
          var leastOverlap = Infinity;
          for (var dx of [0, -115, 115, -230, 230]) for (var dy of offsets) {
            var cx = Math.min(view.width - half - 5, Math.max(half + 5, x + dx));
            var y = Math.min(view.height - 22, Math.max(40, pixel.y + dy));
            var rect = { left:cx-half-3, right:cx+half+3, top:y-11, bottom:y+11 };
            var overlap = occupied.concat(obstacles).reduce(function (total, other) {
              return total + Math.max(0, Math.min(other.right,rect.right)-Math.max(other.left,rect.left)) *
                Math.max(0, Math.min(other.bottom,rect.bottom)-Math.max(other.top,rect.top));
            },0);
            var score = overlap * 1000 + Math.abs(cx-pixel.x) + Math.abs(y-pixel.y);
            if (score < leastOverlap) { leastOverlap = score; best = { x:cx, y:y, rect:rect }; }
          }
          node.style.left = best.x + "px";
          node.style.top = best.y + "px";
          occupied.push(best.rect);
        });
      }
      function scheduleLabels() { if (!frame) frame = requestAnimationFrame(drawLabels); }
      boundary.watch("visible", scheduleLabels);
      view.watch(["extent", "width", "height"], scheduleLabels);
      new MutationObserver(function (changes) {
        if (changes.some(function (change) { return !labelsHost.contains(change.target); })) scheduleLabels();
      }).observe(labelsHost.parentElement, {
        subtree:true, attributes:true, attributeFilter:["class","hidden"]
      });
      window.addEventListener("gis-filter-change", scheduleLabels);
      scheduleLabels();
    });
  }).catch(function () { status("Custom WUA labels are unavailable. Showing the service map."); });

  var fullExtent = null;
  var hl = null;

  /* =========================================================
     SERVICE LOAD
     ========================================================= */

  /* Persistent banner: the toast in status() disappears after 4 seconds, this one stays. */
  function serviceBanner(text) {
    var b = $("serviceBanner");
    if (!b) {
      b = document.createElement("div");
      b.id = "serviceBanner";
      b.setAttribute("role", "alert");
      b.style.cssText = "position:absolute;top:12px;left:50%;transform:translateX(-50%);z-index:30;" +
        "max-width:min(560px,90%);padding:10px 16px;border-radius:10px;font-size:14px;line-height:1.4;" +
        "background:#7a1f1f;color:#fff;box-shadow:0 4px 16px rgba(0,0,0,.35)";
      (document.querySelector(".map-stage") || document.querySelector(".map-shell")).appendChild(b);
    }
    b.textContent = text;
  }

  view.when(function () {
    return service.load();
  }).then(function () {
    var missing = [];
    var visibleIds = new Set(LAYERS.map(function (layer) { return layer.id; }));
    function configureSublayer(sub) {
      var hasVisibleChild = false;
      var children = sub.sublayers;
      if (children && children.forEach) {
        children.forEach(function (child) {
          if (configureSublayer(child)) { hasVisibleChild = true; }
        });
      }
      /* Keep group parents on when they contain one of the selected layers. */
      sub.visible = visibleIds.has(sub.id) || hasVisibleChild;
      return sub.visible;
    }
    if (service.sublayers && service.sublayers.forEach) {
      service.sublayers.forEach(configureSublayer);
    }
    LAYERS.forEach(function (l) {
      var sub = service.findSublayerById(l.id);
      if (sub) { sub.visible = true; } else { missing.push(l.title); }
    });
    if (missing.length === LAYERS.length) {
      serviceBanner("The GIS service is reachable but currently has no layers (server side). " +
                    "The map will work again when the service is restored.");
    } else if (missing.length) {
      serviceBanner("These GIS layers are missing on the server: " + missing.join(", ") + ".");
    }
    fullExtent = service.fullExtent;
    if (fullExtent) {
      return view.goTo({ center: fullExtent.center, scale: INITIAL_MAP_SCALE }).catch(noop);
    }
  }).catch(function (err) {
    console.error("GIS service load failed:", err);
    serviceBanner("The GIS service is unavailable right now (server side). Try again later.");
  });

  view.whenLayerView(service).catch(function (err) {
    console.error("GIS layer could not be drawn:", err);
    status("The GIS layers could not be drawn.", true);
  });

  /* =========================================================
     POPUP HELPERS
     ========================================================= */

  var popupAnchor;
  function positionWuaPopup() {
    var card = $("mapQuickWua");
    if (card.hidden || !popupAnchor) return;
    var point = view.toScreen(popupAnchor);
    if (!point) return;
    var x = point.x, y = point.y;
    card.style.visibility = x < 0 || y < 0 || x > view.width || y > view.height ? "hidden" : "";
    var left = Math.max(4, Math.min(x - card.offsetWidth / 2, view.width - card.offsetWidth - 4));
    var below = y < card.offsetHeight + 14;
    card.classList.toggle("below-anchor", below);
    card.style.left = left + "px";
    card.style.top = (below ? y + 10 : y - card.offsetHeight - 10) + "px";
    card.style.setProperty("--tip-x", (x - left) + "px");
  }
  view.watch("viewpoint", positionWuaPopup);
  view.watch("size", positionWuaPopup);
  new ResizeObserver(positionWuaPopup).observe($("mapQuickWua"));
  var popupWired = false;

  function wirePopup() {
    if (popupWired || !view.popup) { return; }
    popupWired = true;
    view.popup.watch("visible", function (v) {
      if (!v && hl) {
        view.graphics.remove(hl);
        hl = null;
      }
    });
  }

  function highlightSymbol(t) {
    var c = [255, 87, 34];
    if (t === "point") {
      return {
        type: "simple-marker",
        color: [255, 87, 34, 0.35],
        outline: { color: c, width: 2.5 },
        size: 16
      };
    }
    if (t === "polyline") {
      return { type: "simple-line", color: c, width: 5 };
    }
    return {
      type: "simple-fill",
      color: [255, 87, 34, 0.12],
      outline: { color: c, width: 3 }
    };
  }

  /* Some service queries return attributes without geometry even though the
     map Identify operation returns the clicked feature's actual shape.
     Reuse those identified shapes by OBJECTID for Search and Filter. */
  function mergeIdentifiedGeometryForLayer(layerId, features) {
    var cache = Object.create(null);
    if (window.SinchMap && window.SinchMap.getIdentifiedFeatures) {
      window.SinchMap.getIdentifiedFeatures(layerId).forEach(function (entry) {
        if (entry.objectId != null && entry.geometry) {
          cache[String(entry.objectId)] = entry.geometry;
        }
      });
    }
    return (features || []).map(function (feature) {
      if (!feature.geometry) {
        var id = objectIdOf(feature.attributes || {});
        if (id != null && cache[String(id)]) { feature.geometry = cache[String(id)]; }
      }
      return feature;
    });
  }

  /* Highlight returned feature shapes. Never draw an extent rectangle as a
     substitute: selection should follow the actual polygon, line, or point. */
  function highlightQueryResults(layerId, where, extent, geometry) {
    var params = {
      where: where || "1=1",
      outFields: ["*"],
      returnGeometry: true,
      outSpatialReference: view.spatialReference,
      num: 150
    };
    if (geometry) {
      params.geometry = geometry;
      params.spatialRelationship = "intersects";
    }
    return query.executeQueryJSON(SERVICE_URL + "/" + layerId, params).then(function (result) {
      var queried = mergeIdentifiedGeometryForLayer(layerId, result.features || []);
      var missing = queried.filter(function (feature) {
        return !feature.geometry && objectIdOf(feature.attributes || {}) !== null;
      });
      /* Search/filter can use the same Identify operation as a map click when
         the layer query returns attributes but omits the feature geometry. */
      var recover = missing.slice(0, 10).map(function (feature) {
        return identifyFeatureByObjectId(layerId, objectIdOf(feature.attributes || {}))
          .then(function (identified) {
            feature.geometry = identified.geometry;
            feature.attributes = identified.attributes || feature.attributes;
          }).catch(noop);
      });
      return Promise.all(recover).then(function () {
        var found = queried.filter(function (feature) { return !!feature.geometry; });
      selectedExtentLayer.removeAll();
      found.forEach(function (feature) {
        selectedExtentLayer.add(new Graphic({
          geometry: feature.geometry,
          symbol: highlightSymbol(feature.geometry.type)
        }));
      });
      if (!found.length) {
        status("The service did not provide geometry for these selected features.", true);
      } else if (found.length < queried.length) {
        status("Highlighted " + found.length + " of " + queried.length + " matching features.");
      } else if (missing.length > 10) {
        status("Highlighted 10 features. Use a narrower filter to highlight fewer features.");
      }
      });
    }).catch(function (error) {
      console.warn("Could not load feature geometry for highlight:", error);
      status("Could not load the selected feature geometry.", true);
    });
  }

  function anchorFor(g, fallback) {
    if (g.type === "point") { return g; }
    if (g.type === "polygon" && g.centroid) { return g.centroid; }
    return fallback || g.extent.center;
  }

  /* =========================================================
     FEATURE POPUP
     ========================================================= */

  /* opts.keepWua = leave the WUA panel alone (used for canals / structures
     that belong to the WUA that is already selected). */
  function showFeature(layerName, f, clickPoint, count, opts) {
    var attrs = f.attributes || {};
    opts = opts || {};
    if (selectedExtentLayer && !opts.preserveSelectionGraphics) { selectedExtentLayer.removeAll(); }

    lastFeatureIsWua = layerName === "WUA Boundary";
    if (!lastFeatureIsWua) $("mapQuickWua").hidden = true;

    if (layerName !== "WUA Boundary" && !opts.keepWua) { hideWuaInfo(); }

    /* Selecting a WUA: GIS WUA_Code -> database record + nearby canals/structures */
    if (layerName === "WUA Boundary") {
      var selectedWuaCode = getAttr(attrs, WUA_KEY_FIELD);
      if (selectedWuaCode !== null && String(selectedWuaCode).trim() !== "") {
        selectWua(selectedWuaCode, f.geometry);
      } else {
        console.warn("Selected WUA has no " + WUA_KEY_FIELD, attrs);
        status("This WUA feature has no " + WUA_KEY_FIELD + ", so it cannot be linked to the database.", true);
      }
    }

    if (layerName === "WUA Boundary" && opts.quiet) {
      clearHighlight();
      return;
    }

    if (layerName === "WUA Boundary") {
      if (!opts.preserveSelectionGraphics) {
        if (hl) { view.graphics.remove(hl); hl = null; }
        if (f.geometry) {
          hl = new Graphic({ geometry: f.geometry, symbol: highlightSymbol(f.geometry.type) });
          view.graphics.add(hl);
        }
      }
      var code = getAttr(attrs, WUA_KEY_FIELD);
      var name = shortWuaName(attrs, code);
      view.closePopup();
      var content = $("mapQuickWua");
      content.dataset.wuaCode = code;
      content.querySelector("strong").textContent = name + " WUA";
      content.querySelector(".map-wua-code").textContent = "Code " + (code || "Unavailable");
      popupAnchor = clickPoint || (f.geometry && anchorFor(f.geometry));
      $("mapQuickMetrics").textContent = "Loading water records...";
      content.hidden = false;
      positionWuaPopup();
      return;
    }

    var keys = Object.keys(attrs).filter(function (k) {
      var value = attrs[k];
      return value != null && value !== "" && value !== "Null" && !/^(shape|objectid)/i.test(k);
    }).sort(function (a, b) {
      return Number(/name|type|code/i.test(b)) - Number(/name|type|code/i.test(a));
    });
    function attributesTable(fields) {
      return '<table class="wp-kv">' + fields.map(function (field) {
        return kvRow(field, esc(attrs[field]));
      }).join("") + '</table>';
    }
    var g = f.geometry;
    var nameField = null;
    var nameFieldsByLayer = {
      "Canal Network": ["Canal_Name", "Component_Name"],
      "Village Boundary": ["VLENAME_11", "VLENAME_01", "VLENAME", "VILLAGE_NAME", "VILLNAME", "VNAME"],
      "Dam Location": ["Dam_Name", "Name", "Component_Name"],
      "Dam Bund": ["Component_Name", "Dam_Name", "Name"],
      "Dam Wall": ["Component_Name", "Dam_Name", "Name"],
    };
    (nameFieldsByLayer[layerName] || []).some(function (candidate) {
      var actual = keys.find(function (field) { return field.toLowerCase() === candidate.toLowerCase(); });
      if (actual && attrs[actual] != null && String(attrs[actual]).trim() !== "") {
        nameField = actual;
        return true;
      }
      return false;
    });
    if (!nameField) { nameField = keys.find(function (field) { return /name/i.test(field); }); }
    var name = nameField ? attrs[nameField] : layerName;
    var fields = keys.filter(function (field) { return field !== nameField; });
    $("mapFeatureTitle").textContent = name;
    $("mapFeatureRows").innerHTML = attributesTable(keys);
    view.closePopup();
    var content = $("mapQuickWua");
    delete content.dataset.wuaCode;
    content.querySelector("strong").textContent = name;
    content.querySelector(".map-wua-code").textContent = "";
    popupAnchor = g ? anchorFor(g, clickPoint) : clickPoint;
    $("mapQuickMetrics").innerHTML = fields.slice(0, 3).map(function (field) {
      return "<dt>" + esc(field) + "</dt><dd>" + esc(attrs[field]) + "</dd>";
    }).join("");
    content.hidden = false;
    positionWuaPopup();

    wirePopup();

    if (hl) {
      view.graphics.remove(hl);
      hl = null;
    }

    if (!g) { return; }

    hl = new Graphic({ geometry: g, symbol: highlightSymbol(g.type) });
    view.graphics.add(hl);

    var done = g.type === "point"
      ? view.goTo({ target: g, zoom: Math.max(view.zoom, 14) })
      : view.goTo(g.extent.expand(1.4));

    done.catch(noop);
  }

  /* =========================================================
     WUA SELECTION  +  CANALS AROUND IT
     ========================================================= */

  var wuaSel = { code: null, geometry: null, results: null };
  var nearbySeq = 0;
  var nearbyDistance = 500;     /* metres; 0 = only features touching the WUA */
  var nearbyShow = true;
  var nearbyOpen = false;
  var animationCanalsByCode = Object.create(null);
  window.addEventListener("sinch-map-route", function (event) {
    var detail = event.detail || {};
    var code = normalizeCode(detail.code == null ? "" : detail.code);
    var names = Array.isArray(detail.canals) && detail.canals.length ? detail.canals : (detail.names || []);
    animationCanalsByCode[code] = Array.from(new Set(names.map(function (name) { return String(name || "").trim(); }).filter(Boolean)));
    if (wuaSel.code === code) { renderNearby(); }
  });

  /*
   * Cache geometries returned by Identify. Some service queries return
   * attributes without geometry; identified features can fill those gaps.
   */
  var identifiedGeometryByLayer = Object.create(null);
  var selectedWuaGeometry = Object.create(null);

  function objectIdOf(attrs) {
    var keys = Object.keys(attrs || {});
    var key = keys.filter(function (k) { return /^(OBJECTID|FID|OBJECT_ID)$/i.test(k); })[0];
    return key ? String(attrs[key]) : null;
  }

  function rememberIdentifiedFeature(layerName, feature, layerId) {
    if (!feature || !feature.geometry) { return; }
    var id = objectIdOf(feature.attributes);
    var lid = layerId != null ? Number(layerId) : layerIdByTitle(layerName);
    if (id === null || lid === null || lid === undefined) { return; }
    identifiedGeometryByLayer[lid] = identifiedGeometryByLayer[lid] || Object.create(null);
    identifiedGeometryByLayer[lid][id] = {
      objectId: id, layerId: lid, layerName: layerName,
      attributes: feature.attributes || {}, geometry: feature.geometry
    };
    if (layerName === "Canal Network" && feature.geometry.type === "polyline") {
      window.dispatchEvent(new CustomEvent("sinch-map-canal-geometry", {
        detail: { objectId: id, attributes: feature.attributes || {}, geometry: feature.geometry }
      }));
    }
    if (layerName === "WUA Boundary") {
      var code = getAttr(feature.attributes || {}, WUA_KEY_FIELD);
      if (code != null) { selectedWuaGeometry[normalizeCode(code)] = feature.geometry; }
    }
  }

  function cachedFeatureFor(layerId, attrs) {
    var id = objectIdOf(attrs), layer = identifiedGeometryByLayer[Number(layerId)];
    return id && layer ? layer[id] || null : null;
  }


  var DISTANCES = [
    [0, "Inside / touching WUA"], [500, "Within 500 m"],
    [1000, "Within 1 km"], [2000, "Within 2 km"]
  ];

  function selectWua(code, geometry) {
    wuaSel.code = normalizeCode(code);
    wuaSel.geometry = geometry || selectedWuaGeometry[wuaSel.code] || null;
    if (wuaSel.geometry) { selectedWuaGeometry[wuaSel.code] = wuaSel.geometry; }
    wuaSel.results = null;
    nearbyOpen = false;
    nearbyLayer.removeAll();             /* canals / structures are loaded only when the section is opened */
    window.dispatchEvent(new Event("sinch-map-clear"));
    loadWuaInformation(wuaSel.code);     /* database record, by WUA code */
  }

  function nearbySymbol(type, color) {
    if (type === "point") {
      return { type: "simple-marker", style: "diamond", size: 10,
               color: color.concat(0.9), outline: { color: [255, 255, 255], width: 1 } };
    }
    if (type === "polyline") {
      return { type: "simple-line", color: color.concat(0.95), width: 3 };
    }
    return { type: "simple-fill", color: color.concat(0.25), outline: { color: color, width: 1.5 } };
  }

  /* ---- naming of canals / structures --------------------------------------
     Every feature carries the same Project_Name, so that field is useless as a name.
     1) use the field(s) the GIS service itself uses for its map labels, else
     2) use the text field whose values differ most between the features. */

  var layerInfoCache = {};

  function layerInfo(id) {
    if (!layerInfoCache[id]) {
      layerInfoCache[id] = esriRequest(SERVICE_URL + "/" + id, { query: { f: "json" }, responseType: "json" })
        .then(function (r) {
          var di = (r.data && r.data.drawingInfo) || {};
          var labelFields = [];

          (di.labelingInfo || []).forEach(function (li) {
            var info = li.labelExpressionInfo || {};
            var ex = (li.labelExpression || "") + " " + (info.expression || "") + " " + (info.value || "");
            var re = /\[([^\]]+)\]|\$feature\.([A-Za-z0-9_]+)|\$feature\["([^"]+)"\]/g, m;

            while ((m = re.exec(ex))) {
              var f = m[1] || m[2] || m[3];
              if (labelFields.indexOf(f) < 0) { labelFields.push(f); }
            }
          });

          return { labelFields: labelFields,
                   typeField: (di.renderer && di.renderer.field1) || null };
        })
        .catch(function () { return { labelFields: [], typeField: null }; });
    }
    return layerInfoCache[id];
  }

  function keyOf(attrs, name) {
    return Object.keys(attrs || {}).filter(function (k) {
      return k.toLowerCase() === String(name).toLowerCase();
    })[0] || null;
  }

  function hasVal(v) { return v !== null && v !== undefined && v !== "" && v !== "Null" && v !== " "; }

  var SKIP_KEY   = /^(objectid|fid|shape|globalid|gdb_|created_|last_edited|editor|creator)/i;
  var SKIP_CONST = /project|wua|village|taluka|tehsil|district|state|division|region|circle/i;

  function pickLabelFields(features, info) {
    var all = {};
    features.forEach(function (f) { Object.keys(f.attributes || {}).forEach(function (k) { all[k] = 1; }); });

    /* 1) the service's own label field(s) */
    var lf = ((info && info.labelFields) || []).map(function (n) {
      var k = null;
      features.some(function (f) { k = keyOf(f.attributes, n); return k; });
      return k;
    }).filter(Boolean);

    if (lf.length && features.some(function (f) { return lf.some(function (k) { return hasVal(f.attributes[k]); }); })) {
      return lf.slice(0, 2);
    }

    /* 2) most discriminating text field */
    var best = null, bestScore = 0;

    Object.keys(all).forEach(function (k) {
      if (SKIP_KEY.test(k) || SKIP_CONST.test(k)) { return; }

      var seen = {}, distinct = 0, text = 0;
      features.forEach(function (f) {
        var v = f.attributes[k];
        if (hasVal(v) && typeof v === "string") {
          text++;
          if (!seen[v]) { seen[v] = 1; distinct++; }
        }
      });

      if (!text || (features.length > 1 && distinct <= 1)) { return; }

      var score = distinct * 10 + (/name|label|title|canal|structure|code/i.test(k) ? 5 : 0);
      if (score > bestScore) { best = k; bestScore = score; }
    });

    if (best) { return [best]; }

    /* 3) last resort: any *name* field, even if it repeats */
    var any = Object.keys(all).filter(function (k) {
      return /name/i.test(k) && features.some(function (f) { return hasVal(f.attributes[k]); });
    })[0];

    return any ? [any] : [];
  }

  function buildItems(r) {
    var feats = r.features || [];
    var fields = pickLabelFields(feats, r.info);
    var typeKey = null;

    if (r.info && r.info.typeField) {
      feats.some(function (f) { typeKey = keyOf(f.attributes, r.info.typeField); return typeKey; });
    }

    r.items = feats.map(function (f, i) {
      var parts = fields.map(function (k) { return f.attributes[k]; }).filter(hasVal).map(String);
      var label = parts.length ? parts.join(" / ") : "Feature " + (i + 1);
      var type = typeKey && hasVal(f.attributes[typeKey]) ? String(f.attributes[typeKey]) : "";
      return { f: f, label: label, type: type === label ? "" : type };
    });

    r.items.sort(function (x, y) {
      return x.label.localeCompare(y.label, undefined, { numeric: true, sensitivity: "base" });
    });
  }

  function searchZone(geom) {                       /* the WUA, widened by the chosen search distance */
    if (nearbyDistance <= 0) { return geom; }
    try { return geometryEngine.geodesicBuffer(geom, nearbyDistance, "meters"); }
    catch (e) {
      try { return geometryEngine.buffer(geom, nearbyDistance, "meters"); } catch (e2) { return null; }
    }
  }

  function clipToZone(g, zone) {
    if (!zone || g.type === "point") { return g; }
    try { return geometryEngine.intersect(g, zone); } catch (e) { return g; }
  }

  function loadNearby() {
    var seq = ++nearbySeq;
    nearbyLayer.removeAll();
    wuaSel.results = null;
    renderNearby();                      /* shows "Searching..." */

    var geom = wuaSel.geometry;
    if (!geom) { wuaSel.results = []; renderNearby(); return; }

    /* dashed outline of the selected WUA */
    nearbyLayer.add(new Graphic({
      geometry: geom,
      symbol: { type: "simple-fill", color: [0, 0, 0, 0],
                outline: { color: [255, 87, 34], width: 2.5, style: "dash" } }
    }));

    Promise.all(NEARBY_LAYERS.map(function (L) {
      var q = {
        geometry: geom,
        spatialRelationship: "intersects",
        outFields: ["*"],
        returnGeometry: true,
        outSpatialReference: view.spatialReference
      };
      if (nearbyDistance > 0) { q.distance = nearbyDistance; q.units = "meters"; }

      return query.executeQueryJSON(SERVICE_URL + "/" + L.id, q)
        .then(function (r) {
          return layerInfo(L.id).then(function (info) {
            return { layer: L, features: r.features || [], truncated: !!r.exceededTransferLimit, info: info };
          });
        })
        .catch(function (e) {
          console.warn("Nearby query failed for " + L.title, e);
          return { layer: L, features: [], items: [], failed: true };
        });
    })).then(function (results) {
      if (seq !== nearbySeq) { return; }

      results.forEach(function (r) {
        r.features.forEach(function (f) {
          if (!f.geometry && r.layer.title === "Canal Network") {
            var cached = cachedFeatureFor(r.layer.id, f.attributes);
            if (cached) { f.geometry = cached.geometry; }
          }
        });
        buildItems(r);
      });

      /* Draw only the part of each canal / structure that lies inside the search area, never the whole long canal. */
      var zone = searchZone(geom);
      results.forEach(function (r) {
        r.features.forEach(function (f) {
          if (!f.geometry) { return; }
          f.clipped = clipToZone(f.geometry, zone);
          if (!f.clipped) { return; }
          nearbyLayer.add(new Graphic({
            geometry: f.clipped,
            attributes: f.attributes,
            symbol: nearbySymbol(f.clipped.type, r.layer.color)
          }));
        });
      });

      nearbyLayer.visible = nearbyShow;
      wuaSel.results = results;
      renderNearby();
    });
  }

  function renderNearby() {
    var host = $("wuaNearby");
    if (!host) { return; }
    var names = animationCanalsByCode[wuaSel.code] || [];
    if (names.length) {
      host.innerHTML = '<div class="nb-list">' + names.map(function (name) {
        return '<div class="nb-note nb-canal-name">' + esc(name) + '</div>';
      }).join("") + '</div>';
    } else {
      host.innerHTML = '<div class="nb-note">Canal names appear here when the WUA route is loaded in the release cycle animation.</div>';
    }
    var tab = $("wpTabCanals");
    if (tab) { tab.textContent = names.length ? "Canals (" + names.length + ")" : "Canals"; }
  }

  /* Zoom to the features of one layer (optionally filtered) using a server-side extent query. */
  function zoomToWhere(id, where) {
    return query.executeForExtent(SERVICE_URL + "/" + id, {
      where: where || "1=1",
      outSpatialReference: view.spatialReference
    }).then(function (r) {
      if (!r || !r.extent) { throw new Error("no extent"); }
      return view.goTo(r.extent.expand(1.15)).catch(noop);
    });
  }

  /* Request the selected feature's actual shape for Search highlighting. */
  function zoomToObjectId(id, objectId) {
    return query.executeQueryJSON(SERVICE_URL + "/" + id, {
      objectIds: [objectId],
      outFields: ["*"],
      returnGeometry: true,
      outSpatialReference: view.spatialReference
    }).then(function (r) {
      var feature = r && r.features && r.features[0];
      if (!feature || !feature.geometry) { throw new Error("no geometry for selected feature"); }
      selectedExtentLayer.removeAll();
      selectedExtentLayer.add(new Graphic({
        geometry: feature.geometry,
        symbol: highlightSymbol(feature.geometry.type)
      }));
      return view.goTo(feature.geometry.extent.expand(1.2)).catch(noop);
    });
  }

  /* Recover one selected feature's actual geometry through Identify. The
     extent query locates it; the object-ID layer definition makes Identify
     return only that feature. No manual map click is needed. */
  function identifyFeatureByObjectId(layerId, objectId) {
    var oid = String(objectId == null ? "" : objectId);
    if (!/^\d+$/.test(oid)) { return Promise.reject(new Error("invalid object ID")); }
    return query.executeForExtent(SERVICE_URL + "/" + layerId, {
      objectIds: [oid],
      outSpatialReference: view.spatialReference
    }).then(function (extentResult) {
      if (!extentResult || !extentResult.extent) { throw new Error("feature extent unavailable"); }
      var defs = layerDefs();
      defs[layerId] = "OBJECTID = " + oid;
      var params = new IdentifyParameters({
        geometry: extentResult.extent,
        mapExtent: extentResult.extent.expand(1.05),
        width: Math.max(view.width, 512),
        height: Math.max(view.height, 512),
        tolerance: 3,
        returnGeometry: true,
        layerOption: "all",
        layerIds: [Number(layerId)],
        layerDefinitions: defs
      });
      return identify.identify(SERVICE_URL, params).then(function (response) {
        var hits = response.results || [];
        var hit = hits.filter(function (entry) {
          return String(objectIdOf(entry.feature && entry.feature.attributes || {})) === oid;
        })[0];
        if (!hit || !hit.feature || !hit.feature.geometry) {
          throw new Error("Identify returned no feature geometry");
        }
        var layer = LAYERS.filter(function (item) { return item.id === Number(layerId); })[0];
        rememberIdentifiedFeature(hit.layerName || (layer && layer.title) || "", hit.feature, layerId);
        return hit.feature;
      });
    });
  }
  window.SinchMap.getFeatureGeometryByObjectId = identifyFeatureByObjectId;

  var filterInfoSeq = 0;
  function showFilteredFeatureInfo(target, sequence) {
    if (!target) { return; }
    query.executeQueryJSON(SERVICE_URL + "/" + target.id, {
      where: target.where,
      outFields: ["*"],
      returnGeometry: true,
      outSpatialReference: view.spatialReference,
      num: 2
    }).then(function (result) {
      if (sequence !== filterInfoSeq) { return; }
      var rows = mergeIdentifiedGeometryForLayer(target.id, result.features || []);
      if (rows.length !== 1) { return; }
      var feature = rows[0];
      var display = function (f) {
        if (sequence !== filterInfoSeq) { return; }
        showFeature(target.title, f, null, 1, { preserveSelectionGraphics: true });
      };
      if (feature.geometry) { display(feature); return; }
      var oid = objectIdOf(feature.attributes || {});
      if (oid !== null) {
        identifyFeatureByObjectId(target.id, oid).then(display).catch(function (error) {
          console.warn("Filter selected the feature, but its detail geometry was unavailable:", error);
        });
      }
    }).catch(function (error) {
      console.warn("Could not load details for the filtered feature:", error);
    });
  }

  /* =========================================================
     SIMPLE FILTERS: two drop-downs, nothing to remember
       - WUAs in taluka      (values read from the WUA layer)
       - Canal type          (values read from the canal layer's own legend)
     ========================================================= */

  var WUA_ID = layerIdByTitle("WUA Boundary");
  var CANAL_ID = layerIdByTitle("Canal Network");
  var canalFilter = null;                      /* { field, quote } once the canal types are known */

  function sqlValue(v, quote) { return quote ? "'" + String(v).replace(/'/g, "''") + "'" : String(v); }

  function fillSelect(sel, items, allLabel) {
    sel.innerHTML = "";
    var first = document.createElement("option");
    first.value = ""; first.textContent = allLabel;
    sel.appendChild(first);
    items.forEach(function (it) {
      var o = document.createElement("option");
      o.value = it.value; o.textContent = it.label;
      sel.appendChild(o);
    });
  }

  function loadTalukas() {
    if (WUA_ID === null) { $("fltTalukaRow").hidden = true; return; }
    var url = SERVICE_URL + "/" + WUA_ID, base = { where: "1=1", outFields: ["Taluka_Name"], returnGeometry: false };
    query.executeQueryJSON(url, Object.assign({ returnDistinctValues: true, orderByFields: ["Taluka_Name"] }, base))
      .catch(function () { return query.executeQueryJSON(url, base); })     /* server without 'distinct' */
      .then(function (r) {
        var seen = {}, out = [];
        (r.features || []).forEach(function (f) {
          var v = f.attributes.Taluka_Name;
          if (hasVal(v) && !seen[v]) { seen[v] = true; out.push({ value: String(v), label: String(v) }); }
        });
        out.sort(function (a, b) { return a.label.localeCompare(b.label); });
        fillSelect($("fltTaluka"), out, "All talukas");
      })
      .catch(function () { $("fltTalukaRow").hidden = true; });
  }

  var VILLAGE_ID = layerIdByTitle("Village Boundary");
  var WUA_NAME_FIELD = "WUA_Name_Eng";
  var villageField = null;                     /* name field of the village layer, read from the service */
  var wuaQuote = true;                         /* WUA code is text unless the service says it is a number */
  var layerMetaCache = {};

  function layerMeta(id) {
    if (!layerMetaCache[id]) {
      layerMetaCache[id] = esriRequest(SERVICE_URL + "/" + id, { query: { f: "json" }, responseType: "json" })
        .then(function (r) { return r.data || {}; });
      layerMetaCache[id].catch(function () { delete layerMetaCache[id]; });
    }
    return layerMetaCache[id];
  }
  function isNumericField(meta, name) {
    var f = (meta.fields || []).filter(function (x) { return x.name === name; })[0];
    return !!f && /Integer|Double|Single/.test(f.type);
  }

  function loadWuaOptions() {
    var row = $("fltWuaRow");
    if (!row) { return; }
    if (WUA_ID === null || IS_WUA_USER) { row.hidden = true; return; }       /* a WUA user never gets a list of other WUAs */
    layerMeta(WUA_ID).then(function (meta) { wuaQuote = !isNumericField(meta, WUA_KEY_FIELD); }).catch(noop);
    var ctx = document.body.getAttribute("data-ctx") || "";
    fetch(ctx + "/gis/release-map?list=wuas", { credentials: "same-origin", headers: { "Accept": "application/json" } })
      .then(function (response) {
        if (response.status === 401) { window.top.location.replace(ctx + "/index.jsp?expired=1"); throw new Error("session-expired"); }
        if (!response.ok) { throw new Error("WUA list unavailable"); }
        return response.json();
      }).then(function (data) {
      var out = (data.wuas || []).map(function (w) {
        var code = String(w.code || ""), shown = String(w.name || code).replace(/\s+(?:Water User Association|Pani Vapar Sanstha|WUA)\s*$/i, "").trim();
        return { value: code, label: shown + " (" + code + ")" };
      }).filter(function (w) { return w.value; });
      out.sort(function (a, b) { return a.label.localeCompare(b.label); });
      fillSelect($("fltWua"), out, "All WUAs");
    }).catch(function () { row.hidden = true; });
  }

  function loadVillageOptions() {
    var row = $("fltVillageRow");
    if (!row) { return; }
    if (VILLAGE_ID === null) { row.hidden = true; return; }
    layerMeta(VILLAGE_ID).then(function (meta) {
      var fields = (meta.fields || []).filter(function (f) { return f.type === "esriFieldTypeString"; });
      var villageNamePrefs = ["VLENAME_11", "VLENAME_01", "VLENAME"];
      var pick = villageNamePrefs.map(function (preferred) {
        return fields.filter(function (f) { return f.name.toLowerCase() === preferred.toLowerCase(); })[0];
      }).filter(Boolean)[0] ||
        fields.filter(function (f) { return f.name === meta.displayField; })[0] ||
        fields.filter(function (f) { return /vil.*name|vln?e?name|name/i.test(f.name); })[0];
      if (!pick) { throw new Error("no village name field"); }
      villageField = pick.name;
      var base = { where: villageField + " IS NOT NULL", outFields: [villageField], returnGeometry: false };
      return query.executeQueryJSON(SERVICE_URL + "/" + VILLAGE_ID,
          Object.assign({ returnDistinctValues: true, orderByFields: [villageField] }, base))
        .catch(function () { return query.executeQueryJSON(SERVICE_URL + "/" + VILLAGE_ID, base); })
        .then(function (r) {
          var seen = {}, out = [];
          (r.features || []).forEach(function (f) {
            var v = f.attributes[villageField];
            if (hasVal(v) && !seen[v]) { seen[v] = true; out.push({ value: String(v), label: String(v) }); }
          });
          out.sort(function (a, b) { return a.label.localeCompare(b.label); });
          fillSelect($("fltVillage"), out, "All villages");
        });
    }).catch(function () { row.hidden = true; });
  }

  /* Canal types: all types the service can draw (from its legend) ... */
  function loadCanalTypes() {
    if (CANAL_ID === null) { $("fltCanalRow").hidden = true; return; }
    esriRequest(SERVICE_URL + "/" + CANAL_ID, { query: { f: "json" }, responseType: "json" }).then(function (r) {
      var d = r.data || {}, rend = (d.drawingInfo && d.drawingInfo.renderer) || {};
      if (rend.type !== "uniqueValue" || !rend.field1 || rend.field2) { throw new Error("no canal types"); }
      var fld = (d.fields || []).filter(function (f) { return f.name === rend.field1; })[0];
      var numeric = !!fld && /Integer|Double|Single/.test(fld.type);
      var types = (rend.uniqueValueInfos || []).map(function (u) {
        return { value: String(u.value), label: String(u.label || u.value) };
      }).filter(function (t) { return t.label; });
      if (!types.length) { throw new Error("no canal types"); }
      types.sort(function (a, b) { return a.label.localeCompare(b.label); });
      canalFilter = { field: rend.field1, quote: !numeric, all: types };
      return refreshCanalTypes();
    }).catch(function () { $("fltCanalRow").hidden = true; });
  }

  /* ... but the list offers only the types that really exist on the map for the current choice
     (inside the chosen WUA / village / taluka, or anywhere when nothing is chosen). */
  var canalSeq = 0;
  function currentAreaWhere() {
    var wuaSub = service.findSublayerById(WUA_ID), vilSub = VILLAGE_ID === null ? null : service.findSublayerById(VILLAGE_ID);
    if (vilSub && vilSub.definitionExpression) { return { id: VILLAGE_ID, where: vilSub.definitionExpression }; }
    if (wuaSub && wuaSub.definitionExpression) { return { id: WUA_ID, where: wuaSub.definitionExpression }; }
    return null;
  }
  function refreshCanalTypes() {
    if (!canalFilter || !canalFilter.all) { return Promise.resolve(); }
    var mine = ++canalSeq, area = currentAreaWhere(), keep = $("fltCanal").value;
    var geomStep = area
      ? query.executeQueryJSON(SERVICE_URL + "/" + area.id, { where: area.where, returnGeometry: true, outFields: [], outSpatialReference: view.spatialReference })
          .then(function (r) {
            var gs = (r.features || []).map(function (f) { return f.geometry; }).filter(Boolean);
            return gs.length ? (gs.length > 1 ? geometryEngine.union(gs) : gs[0]) : null;
          })
      : Promise.resolve(null);
    return geomStep.then(function (geom) {
      var q = { where: canalFilter.field + " IS NOT NULL", outFields: [canalFilter.field], returnGeometry: false, returnDistinctValues: true };
      if (geom) { q.geometry = geom; q.spatialRelationship = "intersects"; }
      return query.executeQueryJSON(SERVICE_URL + "/" + CANAL_ID, q);
    }).then(function (r) {
      if (mine !== canalSeq) { return; }
      var present = {};
      (r.features || []).forEach(function (f) { present[String(f.attributes[canalFilter.field])] = true; });
      var shown = canalFilter.all.filter(function (t) { return present[t.value]; });
      fillSelect($("fltCanal"), shown, shown.length ? "All canal types" : "No canals here");
      if (keep && shown.some(function (t) { return t.value === keep; })) { $("fltCanal").value = keep; }
      $("fltCanal").disabled = !shown.length;
    }).catch(function () { /* keep the list that is already there */ });
  }

  function selectedLabel(sel) { return sel && sel.value ? sel.selectedOptions[0].textContent : ""; }

  function renderFilterNote() {
    var parts = [];
    if ($("fltTaluka").value) { parts.push("WUAs in " + $("fltTaluka").value + " taluka"); }
    if ($("fltWua") && $("fltWua").value) { parts.push("WUA " + selectedLabel($("fltWua"))); }
    if ($("fltVillage") && $("fltVillage").value) { parts.push("village " + $("fltVillage").value); }
    if ($("fltCanal").value) { parts.push(selectedLabel($("fltCanal")) + " canals"); }
    $("filterNote").textContent = parts.length ? "Showing only: " + parts.join(" and ") + "." : "Everything is shown.";
  }

  function applyFilters() {
    window.gisCheckSession().then(function () {
      var taluka = $("fltTaluka").value, ctype = $("fltCanal").value;
      var wuaCode = $("fltWua") ? $("fltWua").value : "", village = $("fltVillage") ? $("fltVillage").value : "";
      var wuaSub = service.findSublayerById(WUA_ID), canalSub = service.findSublayerById(CANAL_ID);
      var vilSub = VILLAGE_ID === null ? null : service.findSublayerById(VILLAGE_ID);
      var infoSequence = ++filterInfoSeq;

      if (wuaSub) {
        var conds = [];
        if (taluka) { conds.push("Taluka_Name = " + sqlValue(taluka, true)); }
        if (wuaCode) { conds.push(WUA_KEY_FIELD + " = " + sqlValue(wuaCode, wuaQuote)); }
        wuaSub.definitionExpression = conds.length ? conds.join(" AND ") : null;
      }
      if (vilSub && villageField) { vilSub.definitionExpression = village ? villageField + " = " + sqlValue(village, true) : null; }
      if (canalSub && canalFilter) {
        canalSub.definitionExpression = ctype ? canalFilter.field + " = " + sqlValue(ctype, canalFilter.quote) : null;
      }
      window.SinchMap.filters.taluka = taluka;                    /* the release-cycle colours follow the same filter */
      window.SinchMap.filters.wua = wuaCode;
      window.dispatchEvent(new Event("gis-filter-change"));
      renderFilterNote();
      clearHighlight();
      refreshCanalTypes();

      /* A selected canal type is the requested map target. When an area is
         selected too, limit the extent query to that area's service extent. */
      var areaTarget = village && vilSub ? { id: VILLAGE_ID, where: vilSub.definitionExpression }
                     : wuaCode || taluka ? { id: WUA_ID, where: wuaSub.definitionExpression }
                     : null;

      /* A single WUA/village chosen in Filter should open the same info used
         by Search. Broad taluka/canal filters have no single feature to show. */
      var detailTarget = village && vilSub
        ? { id: VILLAGE_ID, where: vilSub.definitionExpression, title: "Village Boundary" }
        : wuaCode && wuaSub
          ? { id: WUA_ID, where: wuaSub.definitionExpression, title: "WUA Boundary" }
          : null;
      if (detailTarget) { showFilteredFeatureInfo(detailTarget, infoSequence); }

      if (ctype && canalSub) {
        var canalQuery = {
          where: canalSub.definitionExpression || "1=1",
          outSpatialReference: view.spatialReference
        };
        var zoomToCanals = function () {
          return query.executeForExtent(SERVICE_URL + "/" + CANAL_ID, canalQuery).then(function (r) {
            if (!r || !r.count || !r.extent) {
              return status("No canals of this type were found in the selected area.", true);
            }
            status(r.count + " matching canal feature(s) shown.");
            return highlightQueryResults(CANAL_ID, canalQuery.where, r.extent, canalQuery.geometry)
              .then(function () { return view.goTo(r.extent.expand(1.3)).catch(noop); });
          });
        };

        if (!areaTarget) { return zoomToCanals(); }
        return query.executeForExtent(SERVICE_URL + "/" + areaTarget.id, {
          where: areaTarget.where || "1=1",
          outSpatialReference: view.spatialReference
        }).then(function (areaResult) {
          if (!areaResult || !areaResult.extent) {
            return status("The selected area has no zoom extent.", true);
          }
          canalQuery.geometry = areaResult.extent;
          canalQuery.spatialRelationship = "intersects";
          return zoomToCanals();
        });
      }

      /* If no canal type is selected, zoom to the most specific selected area. */
      var target = village && vilSub ? { id: VILLAGE_ID, where: vilSub.definitionExpression }
                 : wuaCode || taluka ? { id: WUA_ID, where: wuaSub.definitionExpression }
                 : null;
      if (!target) { return fullExtent ? view.goTo(fullExtent).catch(noop) : null; }

      return query.executeForExtent(SERVICE_URL + "/" + target.id, {
        where: target.where, outSpatialReference: view.spatialReference
      }).then(function (r) {
        if (!r.count) { return status("Nothing matches that choice.", true); }
        status(r.count + " feature(s) shown.");
        if (r.extent) {
          return highlightQueryResults(target.id, target.where, r.extent)
            .then(function () { return view.goTo(r.extent.expand(1.3)).catch(noop); });
        }
      });
    }).catch(function (e) {
      if (e && e.message !== "session-expired") { status("The filter could not be applied.", true); }
    });
  }

  function clearFilters() {
    $("fltTaluka").value = "";
    if ($("fltWua")) { $("fltWua").value = ""; }
    if ($("fltVillage")) { $("fltVillage").value = ""; }
    $("fltCanal").value = "";
    applyFilters();
  }

  if ($("fltTaluka")) {
    $("fltTaluka").addEventListener("change", applyFilters);
    if ($("fltWua")) { $("fltWua").addEventListener("change", applyFilters); }
    if ($("fltVillage")) { $("fltVillage").addEventListener("change", applyFilters); }
    $("fltCanal").addEventListener("change", applyFilters);
    $("filterClear").addEventListener("click", clearFilters);
    loadTalukas();
    loadWuaOptions();
    loadVillageOptions();
    loadCanalTypes();
    renderFilterNote();
  }


  /* =========================================================
     LAYER PANEL (one SVG per eye button)
     ========================================================= */

  var EYE_ON =
    '<svg class="eye-icon" viewBox="0 0 24 24" aria-hidden="true">' +
    '<path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z"></path>' +
    '<circle cx="12" cy="12" r="3"></circle></svg>';

  var EYE_OFF =
    '<svg class="eye-icon" viewBox="0 0 24 24" aria-hidden="true">' +
    '<path d="M3 3l18 18"></path>' +
    '<path d="M10.6 5.1A9.8 9.8 0 0 1 12 5c6 0 10 7 10 7a17 17 0 0 1-3.2 3.9"></path>' +
    '<path d="M6.6 6.6C3.7 8.4 2 12 2 12s4 7 10 7c1.6 0 3-.4 4.3-1"></path>' +
    '<path d="M9.9 9.9a3 3 0 0 0 4.2 4.2"></path></svg>';

  function setEyeState(button, visible) {
    if (!button) { return; }
    button.innerHTML = visible ? EYE_ON : EYE_OFF;
    button.setAttribute("aria-label", visible ? "Hide layer" : "Show layer");
  }

  var list = $("layerList");

  LAYERS.forEach(function (l) {
    var item = document.createElement("div");
    item.className = "layer-item";

    item.innerHTML =
      '<div class="layer-row">' +
        '<button class="eye" aria-label="Hide layer">' + EYE_ON + '</button>' +
        '<img class="swatch" data-swatch="' + l.id + '" alt="" hidden>' +
        '<span>' + l.title + '</span>' +
        '<button class="zoom" title="Zoom to layer">Zoom</button>' +
      '</div>' +
      '<div class="layer-classes" data-classes="' + l.id + '"></div>';

    var row = item.querySelector(".layer-row");
    var eyeButton = row.querySelector(".eye");

    eyeButton.addEventListener("click", function () {
      window.gisCheckSession().then(function () {
        var sub = service.findSublayerById(l.id);
        if (!sub) { return; }

        sub.visible = !sub.visible;
        setEyeState(eyeButton, sub.visible);
        item.classList.toggle("hidden-layer", !sub.visible);
        row.classList.toggle("hidden-layer", !sub.visible);
        view.closePopup();
      }).catch(noop);
    });

    row.querySelector(".zoom").addEventListener("click", function () {
      window.gisCheckSession().then(function () {
        var sub = service.findSublayerById(l.id);

        /* Ask the server for the extent of the layer's features (respects any filter). */
        return zoomToWhere(l.id, sub && sub.definitionExpression).catch(function () {
          return sub.load().then(function () {
            if (!sub.fullExtent) { throw new Error("no extent"); }
            return view.goTo(sub.fullExtent).catch(noop);
          });
        });
      }).catch(function (e) {
        if (e && e.message === "session-expired") { return; }
        status("Could not zoom to " + l.title + ".", true);
      });
    });

    list.appendChild(item);
  });

  /* =========================================================
     LEGEND SYMBOLS (from the service legend)
     ========================================================= */

  function img(it) {
    return "data:" + (it.contentType || "image/png") + ";base64," + it.imageData;
  }

  function buildLegend(layers) {
    var host = $("legendHost");
    if (!host) { return; }
    host.replaceChildren();
    var group = document.createElement("div");
    group.className = "layer-group";
    group.textContent = "Gosikhurd National Project";
    host.appendChild(group);
    LAYERS.forEach(function (l) {
      var info = layers.filter(function (L) { return L.layerId === l.id; })[0];
      var items = ((info && info.legend) || []).filter(function (it) { return it.imageData; });
      if (!items.length) { return; }
      var block = document.createElement("div");
      block.className = "lg-item";
      var head = document.createElement("div");
      head.className = "lg-head";
      if (items.length === 1) {
        var one = document.createElement("img");
        one.alt = ""; one.src = img(items[0]);
        head.appendChild(one);
      }
      var name = document.createElement("span");
      name.textContent = l.title;
      head.appendChild(name);
      block.appendChild(head);
      if (items.length > 1) {
        var grid = document.createElement("div");
        grid.className = "lg-classes";
        items.forEach(function (it) {
          var cell = document.createElement("div");
          cell.className = "lg-cls";
          var im = document.createElement("img");
          im.alt = ""; im.src = img(it);
          var tx = document.createElement("span");
          tx.textContent = it.label || "";
          cell.append(im, tx);
          grid.appendChild(cell);
        });
        block.appendChild(grid);
      }
      host.appendChild(block);
    });
    if (host.children.length === 1) {
      var none = document.createElement("div");
      none.className = "search-note";
      none.textContent = "The legend is not available right now.";
      host.appendChild(none);
    }
  }

  esriRequest(SERVICE_URL + "/legend", { query: { f: "json" }, responseType: "json" })
    .then(function (r) {
      buildLegend((r.data && r.data.layers) || []);
      ((r.data && r.data.layers) || []).forEach(function (L) {
        var items = (L.legend || []).filter(function (it) { return it.imageData; });
        var sw = document.querySelector('[data-swatch="' + L.layerId + '"]');

        if (!sw || !items.length) { return; }

        sw.src = img(items[0]);
        sw.hidden = false;

        if (items.length > 1) {
          var host = document.querySelector('[data-classes="' + L.layerId + '"]');

          var disclosure = document.createElement("details");
          disclosure.className = "layer-symbols";
          var caption = document.createElement("summary");
          caption.textContent = "Symbols (" + items.length + ")";
          disclosure.appendChild(caption);
          host.before(disclosure);
          disclosure.appendChild(host);
          items.forEach(function (it) {
            var d = document.createElement("div");
            d.className = "cls";
            d.innerHTML = '<img alt="" src="' + img(it) + '"><span></span>';
            d.querySelector("span").textContent = it.label || "";
            host.appendChild(d);
          });
        }
      });
    })
    .catch(function (e) {
      console.warn("Legend symbols unavailable:", e);
      buildLegend([]);
    });

  /* =========================================================
     SEARCH
     ========================================================= */

  var SEARCH = {
    wua: {
      layerId: 6,
      label: "WUA Boundary",
      pref: ["WUA_Name_Eng", "WUA_NAME_ENG", "WUA_Name"],
      codeRe: /^WUA_Code$/i,
      hint: "Type to filter WUA names"
    },
    village: {
      layerId: 9,
      label: "Village Boundary",
      pref: ["VLENAME_11", "VLENAME_01", "VLENAME"],
      codeRe: /^VLNCODE$/i,
      hint: "Type to filter village names"
    }
  };

  var searchKind = "wua";

  function loadNames(kind) {
    var s = SEARCH[kind];

    if (s.promise) { return s.promise; }

    var url = SERVICE_URL + "/" + s.layerId;

    s.promise = esriRequest(url, { query: { f: "json" }, responseType: "json" })
      .then(function (r) {
        var fields = r.data.fields || [];

        var strs = fields
          .filter(function (f) { return f.type === "esriFieldTypeString"; })
          .map(function (f) { return f.name; });

        var oidF = fields.filter(function (f) { return f.type === "esriFieldTypeOID"; })[0];

        s.oid = oidF ? oidF.name : "OBJECTID";
        s.nameField = null;

        s.pref.forEach(function (p) {
          strs.forEach(function (n) {
            if (!s.nameField && n.toLowerCase() === p.toLowerCase()) {
              s.nameField = n;
            }
          });
        });

        if (!s.nameField) {
          s.nameField = strs.filter(function (n) { return /name/i.test(n); })[0] || strs[0];
        }

        var codeF = fields.filter(function (f) { return s.codeRe.test(f.name); })[0];
        s.codeField = codeF ? codeF.name : null;

        if (!s.nameField) {
          throw new Error("No name field found on layer " + s.layerId);
        }

        var out = [s.oid, s.nameField];
        if (s.codeField) { out.push(s.codeField); }

        return query.executeQueryJSON(url, {
          where: "1=1",
          outFields: out,
          returnGeometry: false,
          orderByFields: [s.nameField]
        });
      })
      .then(function (res) {
        s.truncated = !!res.exceededTransferLimit;

        s.items = res.features
          .map(function (f) {
            return {
              oid: f.attributes[s.oid],
              name: f.attributes[s.nameField],
              code: s.codeField ? f.attributes[s.codeField] : ""
            };
          })
          .filter(function (x) { return x.name; });

        return s.items;
      });

    s.promise.catch(function (e) {
      console.error("Search list failed:", e);
      s.promise = null;
    });

    return s.promise;
  }

  function renderNames() {
    var s = SEARCH[searchKind];
    var box = $("searchList");
    var note = $("searchNote");
    var q = $("searchInput").value.trim().toLowerCase();

    if (!s.items) {
      box.innerHTML = '<div class="search-empty">Loading names...</div>';
      note.textContent = "";
      return;
    }

    var hits = s.items.filter(function (x) {
      return !q ||
        String(x.name).toLowerCase().indexOf(q) > -1 ||
        String(x.code).toLowerCase().indexOf(q) > -1;
    });

    box.innerHTML = "";

    if (!hits.length) {
      box.innerHTML = '<div class="search-empty">No match found.</div>';
    }

    hits.slice(0, 300).forEach(function (x) {
      var b = document.createElement("button");
      b.type = "button";
      b.className = "search-item";
      b.setAttribute("role", "option");
      b.innerHTML = "<span></span>" + (x.code ? "<small></small>" : "");
      b.firstChild.textContent = x.name;
      if (x.code) { b.lastChild.textContent = x.code; }

      b.addEventListener("click", function () { pickName(searchKind, x); });
      box.appendChild(b);
    });

    note.textContent = hits.length + " of " + s.items.length +
      (s.truncated ? "+" : "") + " shown" +
      (hits.length > 300 ? " (first 300)" : "");
  }

  function pickName(kind, item) {
    var s = SEARCH[kind];

    window.gisCheckSession()
      .then(function () {
        return query.executeQueryJSON(SERVICE_URL + "/" + s.layerId, {
          objectIds: [item.oid],
          outFields: ["*"],
          returnGeometry: true,
          outSpatialReference: view.spatialReference
        });
      })
      .then(function (r) {
        var f = r.features[0];

        if (!f) { return status("That feature could not be found.", true); }
        f = mergeIdentifiedGeometryForLayer(s.layerId, [f])[0];

        var sub = service.findSublayerById(s.layerId);

        /* Make sure the searched layer is visible. */
        if (sub && !sub.visible) {
          sub.visible = true;

          var sw = document.querySelector('[data-swatch="' + s.layerId + '"]');

          if (sw) {
            var it = sw.closest(".layer-item");

            if (it) {
              it.classList.remove("hidden-layer");
              it.querySelector(".layer-row").classList.remove("hidden-layer");
              setEyeState(it.querySelector(".eye"), true);
            }
          }
        }

        var showAndZoom = function (feature) {
          rememberIdentifiedFeature(s.label, feature, s.layerId);
          showFeature(s.label, feature, null, 1);
          if (feature.geometry && feature.geometry.extent) {
            return view.goTo(feature.geometry.extent.expand(1.2)).catch(noop);
          }
        };

        if (f.geometry) { return showAndZoom(f); }

        return identifyFeatureByObjectId(s.layerId, item.oid).then(showAndZoom).catch(function (error) {
          /* Keep the attribute details useful even when geometry recovery fails. */
          showFeature(s.label, f, null, 1);
          console.warn("Search found attributes but could not recover geometry:", error);
          status("Feature details loaded, but the service did not provide its boundary geometry.", true);
        });
      })
      .catch(function (e) {
        if (e && e.message !== "session-expired") {
          status("Could not load that feature. Please try again.", true);
        }
      });
  }

  function showSearch() {
    var s = SEARCH[searchKind];

    $("searchInput").placeholder = s.hint;
    renderNames();

    loadNames(searchKind)
      .then(renderNames)
      .catch(function () {
        $("searchList").innerHTML =
          '<div class="search-empty">Names could not be loaded. Try again shortly.</div>';
      });
  }

  $("searchInput").addEventListener("input", renderNames);

  document.querySelectorAll("#searchSeg button").forEach(function (b) {
    b.addEventListener("click", function () {
      searchKind = b.dataset.kind;

      document.querySelectorAll("#searchSeg button").forEach(function (o) {
        o.classList.toggle("on", o === b);
      });

      $("searchInput").value = "";
      showSearch();
    });
  });

  /* =========================================================
     TOOLBAR
     ========================================================= */

  $("zoomIn").onclick = function () { view.goTo({ zoom: view.zoom + 1 }); };
  $("zoomOut").onclick = function () { view.goTo({ zoom: view.zoom - 1 }); };
  $("goHome").onclick = function () { if (fullExtent) { view.goTo(fullExtent); } };

  $("locate").onclick = function () {
    if (!navigator.geolocation) {
      return status("Location is not available in this browser.", true);
    }

    navigator.geolocation.getCurrentPosition(
      function (p) {
        view.goTo({ center: [p.coords.longitude, p.coords.latitude], zoom: 13 });
      },
      function () { status("Location permission was denied.", true); }
    );
  };

  /* =========================================================
     PANELS
     ========================================================= */

  var tools = document.querySelectorAll(".tool[data-panel]");

  function openPanel(id) {
    $("mapQuickWua").hidden = true;
    $("wuaInfoPanel").hidden = true;
    document.querySelectorAll(".panel").forEach(function (p) {
      p.classList.toggle("open", p.id === id && !p.classList.contains("open"));
    });

    tools.forEach(function (t) {
      t.classList.toggle("active",
        $(t.dataset.panel).classList.contains("open") && t.dataset.panel === id);
    });

    if (id === "searchPanel" && $("searchPanel").classList.contains("open")) {
      showSearch();
      setTimeout(function () { $("searchInput").focus(); }, 50);
    }
  }

  tools.forEach(function (t) {
    t.addEventListener("click", function () { openPanel(t.dataset.panel); });
  });

  document.querySelectorAll("[data-close]").forEach(function (b) {
    b.addEventListener("click", function () {
      var closing = b.closest(".panel");
      closing.classList.remove("open");
      if (closing.id === "mapFeatureAttributes") { clearHighlight(); }     /* the highlight goes away with its info panel */
      tools.forEach(function (t) { t.classList.remove("active"); });
    });
  });

  /* =========================================================
     LEGEND + SCALE
     ========================================================= */

  /* The legend is drawn by buildLegend() from the service legend (compact, like the Layers panel). */

  new ScaleBar({ view: view, container: "scaleHost", unit: "metric" });

  /* =========================================================
     BASEMAP
     ========================================================= */

  var bl = $("basemapList");

  BASEMAPS.forEach(function (b) {
    var btn = document.createElement("button");
    btn.className = "base-opt";
    btn.textContent = b.title;
    btn.dataset.id = b.id;

    btn.onclick = function () {
      autoBasemap = false;
      currentBase = b.id;
      map.basemap = b.id;
      $("mapBasemap").textContent = b.title + " \u25BE";
      markBase();
    };

    bl.appendChild(btn);
  });

  function markBase() {
    bl.querySelectorAll(".base-opt").forEach(function (o) {
      o.classList.toggle("sel", o.dataset.id === currentBase);
    });
  }

  markBase();

  /* =========================================================
     ESRI THEME
     ========================================================= */

  function syncEsriTheme() {
    var mode = window.GISTheme.get();

    document.documentElement.classList.toggle("calcite-mode-dark", mode === "dark");
    document.documentElement.classList.toggle("calcite-mode-light", mode === "light");

    $("esri-theme").href =
      "https://js.arcgis.com/4.30/esri/themes/" + (mode === "light" ? "light" : "dark") + "/main.css";

    if (autoBasemap) {
      currentBase = themeBasemap();
      map.basemap = currentBase;
      markBase();
    }
  }

  window.addEventListener("gis-theme-change", syncEsriTheme);
  syncEsriTheme();

  /* =========================================================
     COORDINATES
     ========================================================= */

  view.on("pointer-move", function (e) {
    var p = view.toMap({ x: e.x, y: e.y });

    if (p && p.longitude != null) {
      $("coordVal").textContent =
        p.longitude.toFixed(6) + "\u00B0, " + p.latitude.toFixed(6) + "\u00B0";
    }
  });

  /* =========================================================
     MAP CLICK -> IDENTIFY -> POPUP (+ WUA database info)
     ========================================================= */

  /* Dense array (index = sublayer id) so identify honours active filters. */
  function layerDefs() {
    var defs = [];
    var max = Math.max.apply(null, LAYERS.map(function (l) { return l.id; }));
    for (var i = 0; i <= max; i++) { defs.push("1=1"); }
    LAYERS.forEach(function (l) {
      var sub = service.findSublayerById(l.id);
      if (sub && sub.definitionExpression) { defs[l.id] = sub.definitionExpression; }
    });
    return defs;
  }

  view.on("click", function (evt) {
    window.gisCheckSession()
      .then(function () {
        var params = new IdentifyParameters({
          geometry: evt.mapPoint,
          mapExtent: view.extent,
          width: view.width,
          height: view.height,
          tolerance: 6,
          returnGeometry: true,
          layerOption: "visible",
          layerDefinitions: layerDefs(),
          layerIds: LAYERS
            .filter(function (l) { return service.findSublayerById(l.id)?.visible; })
            .map(function (l) { return l.id; })
        });

        if (!params.layerIds.length) {
          return status("Turn on a layer to identify features.", true);
        }

        return identify.identify(SERVICE_URL, params).then(function (res) {
          var hits = res.results || [];

          if (!hits.length) {
            hideWuaInfo();
            clearHighlight();
            $("mapFeatureRows").replaceChildren();
            $("mapFeatureAttributes").classList.remove("open");
            view.closePopup();
            return status("No feature found at that location.");
          }

          if (IS_WUA_USER) {
            /* A WUA user can open its own WUA only; nothing about other WUAs or other layers is shown. */
            var mine = hits.filter(function (h) {
              return h.layerName === "WUA Boundary" && OWN_WUA &&
                normalizeCode(getAttr(h.feature.attributes, WUA_KEY_FIELD)) === normalizeCode(OWN_WUA);
            });
            if (!mine.length) {
              hideWuaInfo();
              clearHighlight();
              $("mapFeatureRows").replaceChildren();
              $("mapFeatureAttributes").classList.remove("open");
              return status("You can view the details of your own WUA only.", true);
            }
            hits = mine;
          }

          hits.forEach(function (hit) {
            var lid = hit.layerId != null ? hit.layerId : layerIdByTitle(hit.layerName);
            rememberIdentifiedFeature(hit.layerName, hit.feature, lid);
          });

          hits.sort(function (a, b) {
            return (PRIORITY[a.layerName] || 9) - (PRIORITY[b.layerName] || 9);
          });

          var top = hits[0];
          var wuaHit = hits.filter(function (h) { return h.layerName === "WUA Boundary"; })[0];
          var wuaCode = wuaHit ? getAttr(wuaHit.feature.attributes, WUA_KEY_FIELD) : null;
          var inWua = top.layerName !== "WUA Boundary" && wuaCode;

          /* A canal / structure inside a WUA keeps (or switches) the WUA panel */
          showFeature(top.layerName, top.feature, evt.mapPoint, hits.length, { keepWua: !!inWua });

          if (inWua && normalizeCode(wuaCode) !== wuaSel.code) {
            selectWua(wuaCode, wuaHit.feature.geometry);
          }
        });
      })
      .catch(function (e) {
        if (e && e.message !== "session-expired") {
          status("Could not identify that feature. Please try again.", true);
        }
      });
  });

  /* =========================================================
     CLOSE WUA INFORMATION PANEL
     ========================================================= */

  var closeBtn = $("wuaInfoClose");

  if (closeBtn) {
    closeBtn.addEventListener("click", function () { hideWuaInfo(); clearHighlight(); });
  }

  var expandBtn = $("wuaInfoExpand");

  if (expandBtn) {
    expandBtn.addEventListener("click", function () {
      setWuaExpanded(!$("wuaInfoPanel").classList.contains("expanded"));
    });
  }

  var zoomBtn = $("wuaInfoZoom");

  if (zoomBtn) {
    zoomBtn.addEventListener("click", function () {
      if (wuaSel.geometry) {
        view.goTo(wuaSel.geometry.extent.expand(1.4)).catch(noop);
      } else {
        status("The WUA geometry is not available.", true);
      }
    });
  }

});
