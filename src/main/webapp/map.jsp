<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    response.setHeader("Cache-Control", "no-store");

    String ctx = request.getContextPath();
    String username = (String) session.getAttribute("username");

    if (username == null) {
        response.sendRedirect(ctx + "/login.jsp?expired=1");
        return;
    }

    String gisServiceUrl = java.util.Objects.toString(System.getenv("GIS_MAP_SERVICE_URL"), "").trim();
    if (!gisServiceUrl.matches("https?://[^\\s]+")) { gisServiceUrl = ""; }
    String role = (String) session.getAttribute("role");
    String ownWua = "wua".equalsIgnoreCase(role) ? (String) session.getAttribute("wuaCode") : null;
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Map | SinchAI</title>

    <%@ include file="/WEB-INF/partials/head-theme.jspf" %>

    <link rel="stylesheet" href="<%= ctx %>/css/base.css">
    <link rel="stylesheet" href="<%= ctx %>/css/map.css?v=5">
    <link rel="stylesheet" href="<%= ctx %>/css/map-release.css?v=5">
    <link rel="stylesheet" href="<%= ctx %>/css/map-layout.css?v=5">
    <link id="esri-theme" rel="stylesheet"
          href="https://js.arcgis.com/4.30/esri/themes/dark/main.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-3">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
    <link rel="stylesheet" href="<%= ctx %>/css/map-workbench.css?v=map-records-2">
    <link rel="stylesheet" href="<%= ctx %>/css/map-polish.css?v=1">
</head>

<body class="page-fit map-workbench" data-map-service="<%= h(gisServiceUrl) %>" data-map-user="<%= h(username) %>" data-role="<%= h(role) %>" data-own-wua="<%= h(ownWua == null ? "" : ownWua) %>" style="height:100dvh;overflow:hidden" data-ctx="<%= ctx %>">

<% String navActive = "map"; %>
<%@ include file="/WEB-INF/partials/app-header.jspf" %>


<main class="map-shell">

  <!-- LEFT: the map and its tools -->
  <div class="map-stage">

    <!-- MAP -->
    <div id="viewDiv"></div>
    <aside id="mapQuickWua" class="map-wua-popup" hidden aria-label="Selected WUA">
      <div class="map-quick-wua-head">
        <div><strong></strong><span class="map-wua-code"></span></div>
        <button id="mapQuickMore" type="button" title="More info" aria-label="More info">&#9432;</button>
        <button id="mapQuickClose" type="button" aria-label="Close WUA popup">&times;</button>
      </div>
      <dl id="mapQuickMetrics"></dl>
    </aside>
    <% if ("wua".equalsIgnoreCase(role)) { %>
    <p class="map-role-notice">Release history and animation for your WUA</p>
    <% } %>
    <div class="map-quick-tools" role="toolbar" aria-label="Map actions">
      <button id="mapDownload" type="button" title="Download map image" aria-label="Download map image"><svg viewBox="0 0 24 24"><path d="M12 3v12m-5-5 5 5 5-5M5 20h14"/></svg></button>
      <button id="mapFullscreen" type="button" title="Full screen" aria-label="Full screen"><svg viewBox="0 0 24 24"><path d="M9 4H4v5m11-5h5v5M4 15v5h5m11-5v5h-5"/></svg></button>
      <button id="mapPlayback" type="button" title="Release cycle animation" aria-label="Release cycle animation" aria-expanded="false"><svg viewBox="0 0 24 24"><path d="m8 5 12 7-12 7z"/></svg></button>
    </div>
    <button id="mapBasemap" type="button" data-panel="basemapPanel" aria-label="Choose basemap">Topo &#9662;</button>

    <!-- LEFT MAP TOOLBAR -->
    <div class="toolbar" role="toolbar" aria-label="Map tools">

        <button class="tool" id="zoomIn" data-tip="Zoom in" aria-label="Zoom in">
            <svg viewBox="0 0 24 24"><path d="M12 5v14M5 12h14"/></svg>
        </button>

        <button class="tool" id="zoomOut" data-tip="Zoom out" aria-label="Zoom out">
            <svg viewBox="0 0 24 24"><path d="M5 12h14"/></svg>
        </button>

        <div class="tool-sep"></div>

        <button class="tool" id="goHome" data-tip="Full extent" aria-label="Full extent">
            <svg viewBox="0 0 24 24"><path d="M3 11l9-8 9 8M5 10v10h5v-6h4v6h5V10"/></svg>
        </button>

        <button class="tool" data-panel="searchPanel" data-tip="Search" aria-label="Search">
            <svg viewBox="0 0 24 24"><circle cx="11" cy="11" r="7"/><path d="M20 20l-4-4"/></svg>
        </button>

        <button class="tool" data-panel="layersPanel" data-tip="Layers" aria-label="Layers">
            <svg viewBox="0 0 24 24"><path d="M12 3l9 5-9 5-9-5 9-5zM3 13l9 5 9-5M3 17l9 5 9-5"/></svg>
        </button>

        <details class="map-extra-tools"><summary title="More map tools" aria-label="More map tools">&#8943;</summary>
        <div class="map-extra-list">
        <button class="tool" data-panel="filterPanel" data-tip="Filter" aria-label="Filter">
            <svg viewBox="0 0 24 24"><path d="M3 5h18l-7 8v6l-4-2v-4L3 5z"/></svg>
        </button>

        <button class="tool" data-panel="legendPanel" data-tip="Legend" aria-label="Legend">
            <svg viewBox="0 0 24 24"><path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/></svg>
        </button>

<button class="tool" id="locate" data-tip="My location" aria-label="My location">
            <svg viewBox="0 0 24 24">
                <circle cx="12" cy="12" r="3"/><circle cx="12" cy="12" r="8"/>
                <path d="M12 1v3M12 20v3M1 12h3M20 12h3"/>
            </svg>
        </button>
        </div></details>

    </div>


    <!-- LAYERS PANEL -->
    <section class="panel" id="layersPanel">
        <div class="panel-head">
            <span>Layers</span>
            <button data-close aria-label="Close">&times;</button>
        </div>
        <div class="panel-body">
            <div class="layer-group">Gosikhurd National Project</div>
            <div id="layerList"></div>
        </div>
    </section>

    <section class="panel" id="mapFeatureAttributes">
        <div class="panel-head"><span id="mapFeatureTitle">More info</span><button type="button" data-close aria-label="Close">&times;</button></div>
        <div class="panel-body" id="mapFeatureRows"></div>
    </section>

    <!-- SEARCH PANEL -->
    <section class="panel" id="searchPanel">
        <div class="panel-head">
            <span>Search</span>
            <button data-close aria-label="Close">&times;</button>
        </div>
        <div class="panel-body">
            <div class="seg" id="searchSeg">
                <button type="button" class="on" data-kind="wua">WUA</button>
                <button type="button" data-kind="village">Villages</button>
            </div>
            <input id="searchInput" class="search-input" type="search"
                   placeholder="Type to filter WUA names" autocomplete="off">
            <div id="searchList" class="search-list" role="listbox"></div>
            <div id="searchNote" class="search-note"></div>
        </div>
    </section>

    <!-- FILTER PANEL -->
    <section class="panel" id="filterPanel">
        <div class="panel-head">
            <span>Filter</span>
            <button data-close aria-label="Close">&times;</button>
        </div>
        <div class="panel-body">
            <div id="fltTalukaRow">
                <label class="flt-lbl" for="fltTaluka">Show WUAs in taluka</label>
                <select id="fltTaluka" class="search-input"><option value="">All talukas</option></select>
            </div>

            <div id="fltWuaRow">
                <label class="flt-lbl" for="fltWua">Show WUA</label>
                <select id="fltWua" class="search-input"><option value="">All WUAs</option></select>
            </div>

            <div id="fltVillageRow">
                <label class="flt-lbl" for="fltVillage">Show village</label>
                <select id="fltVillage" class="search-input"><option value="">All villages</option></select>
            </div>

            <div id="fltCanalRow">
                <label class="flt-lbl" for="fltCanal">Show canals of type <small id="fltCanalHint">(only types present on the map)</small></label>
                <select id="fltCanal" class="search-input"><option value="">All canal types</option></select>
            </div>

            <div class="flt-actions">
                <button type="button" class="btn btn-ghost btn-sm" id="filterClear">Show everything</button>
            </div>
            <div id="filterNote" class="search-note"></div>
        </div>
    </section>

    <!-- LEGEND PANEL -->
    <section class="panel" id="legendPanel">
        <div class="panel-head">
            <span>Legend</span>
            <button data-close aria-label="Close">&times;</button>
        </div>
        <div class="panel-body">
            <div id="legendHost"></div>
        </div>
    </section>

    <!-- BASEMAP PANEL -->
    <section class="panel" id="basemapPanel">
        <div class="panel-head">
            <span>Basemap</span>
            <button data-close aria-label="Close">&times;</button>
        </div>
        <div class="panel-body" id="basemapList"></div>
    </section>

    <!-- COORDINATES -->
    <div class="coord-bar">
        <span class="tag">XY</span>
        <span class="val" id="coordVal">--, --</span>
    </div>

    <!-- SCALE -->
    <div class="scale-box">
        <div id="scaleHost"></div>
    </div>

    <!-- STATUS -->
    <div class="status" id="status" role="status"></div>

  <aside id="sidebar" aria-label="Release cycle and WUA details">

    <aside id="wuaInfoPanel" hidden>
        <div class="wua-head">
            <div>
                <div class="wua-title" id="wuaInfoTitle">WUA Information</div>
                <div class="wua-sub" id="wuaInfoSub"></div>
            </div>
            <div class="wua-actions">
                <button type="button" id="wuaInfoZoom" title="Zoom to this WUA" aria-label="Zoom to this WUA">
                    <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="M20 20l-4-4M11 8v6M8 11h6"/></svg>
                </button>
                <button type="button" id="wuaInfoClose" aria-label="Close">&times;</button>
            </div>
        </div>
        <div class="wua-body" id="wuaInfoBody"></div>
        <div class="map-selected-path" id="mapSelectedPath" hidden></div>
    </aside>

  </aside>

  </div><!-- /map-stage -->
  <section id="mapHistory" hidden aria-label="Selected WUA records">
    <header><strong id="mapHistoryTitle" tabindex="-1"></strong>
      <div class="map-record-views" aria-label="Records to display">
        <button type="button" id="mapRequestsView" aria-pressed="true">Water requests</button>
        <button type="button" id="mapReleaseView" aria-pressed="false" hidden>Release history</button>
      </div>
      <div class="map-history-tools" id="mapHistoryTools" hidden>
        <input id="mapHistorySearch" type="search" placeholder="Search water requests" aria-label="Search in the table">
        <select id="mapHistoryCycle" aria-label="Filter release history by cycle"><option value="">All cycles</option></select>
        <button type="button" id="mapHistoryCsv" class="sc-export-icon sc-export-csv" title="Export CSV" aria-label="Export CSV"></button>
        <button type="button" id="mapHistoryPdf" class="sc-export-icon sc-export-pdf" title="Save as PDF" aria-label="Save as PDF"></button>
      </div>
      <button type="button" id="mapWuaDetails">More info</button>
      <button type="button" id="mapHistoryClose" aria-label="Close WUA panel">&times;</button>
    </header>
    <div class="map-history-layout"><div id="mapHistorySummary"></div><div id="mapRequestRows"></div><div id="mapHistoryRows" hidden></div></div>
  </section>
</main>


<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/main.js"></script>
<script src="https://js.arcgis.com/4.30/"></script>
  <script src="<%= ctx %>/js/map.js?v=initial-scale-5km-1"></script>
  <script src="<%= ctx %>/js/map-release.js?v=balanced-flow-37"></script>

<script src="<%= ctx %>/js/map-workbench.js?v=history-actuals-4"></script>
<script defer src="<%= ctx %>/js/portal-chat.js?v=map-header-chat-12" data-context="<%= ctx %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</body>
</html>
