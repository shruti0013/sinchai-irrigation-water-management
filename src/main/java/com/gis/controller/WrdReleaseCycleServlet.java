package com.gis.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.Cycle;
import com.gis.db.ReleaseDAO.ReleaseException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** One release cycle: WUA-wise schedule, actual release and the workflow buttons. */
@WebServlet("/wrd/release-cycle")
public class WrdReleaseCycleServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = WebUtil.requireRole(request, response, "wrd");
        if (session == null) { return; }
        WebUtil.loadFlash(request, session);

        int id = WebUtil.intOr(WebUtil.str(request, "id"), 0);

        try {
            Cycle cycle = ReleaseDAO.getCycle(id);
            if (cycle == null) {
                WebUtil.err(session, "Release cycle not found.");
                response.sendRedirect(request.getContextPath() + "/wrd/releases");
                return;
            }

            request.setAttribute("cycle", cycle);
            request.setAttribute("canExtendSeason", ReleaseDAO.canCreateNextSeasonExtension(id));
            request.setAttribute("entries", ReleaseDAO.getEntries(id));
            request.setAttribute("reqCounts", ReleaseDAO.requestCounts(id));
            request.setAttribute("entitlements", ReleaseDAO.entitlementsFor(cycle));
            try {
                request.setAttribute("history", ReleaseDAO.getHistory(id));
                request.setAttribute("actualLog", ReleaseDAO.getActualLog(id));
            } catch (SQLException e) {          // the history is only extra information: never block the page for it
                e.printStackTrace();
                request.setAttribute("flashErr", "The cycle history could not be loaded right now. The rest of the page is unaffected.");
            }

            request.getRequestDispatcher("/WEB-INF/views/wrd-release-cycle.jsp").forward(request, response);

        } catch (SQLException e) {
            e.printStackTrace();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load the release cycle.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        HttpSession session = WebUtil.requireRole(request, response, "wrd");
        if (session == null) { return; }

        if (!WebUtil.csrfOk(request, session)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid form token. Reload the page.");
            return;
        }

        int id = WebUtil.intOr(WebUtil.str(request, "id"), 0);
        String action = WebUtil.str(request, "action");
        String user = (String) session.getAttribute("username");
        String target = request.getContextPath() + "/wrd/release-cycle?id=" + id;

        try {
            switch (action) {

                case "update":
                    ReleaseDAO.updateCycle(id,
                            WebUtil.date(WebUtil.str(request, "startDate")),
                            WebUtil.date(WebUtil.str(request, "endDate")),
                            WebUtil.dec(WebUtil.str(request, "available")),
                            WebUtil.str(request, "damId"),
                            WebUtil.str(request, "remarks"));
                    WebUtil.ok(session, "Cycle details saved.");
                    break;

                case "refresh":
                    ReleaseDAO.refreshEntries(id);
                    WebUtil.ok(session, "WUA figures refreshed from the Water Request module.");
                    break;

                case "saveSelection":
                    applySelection(request, id, user);
                    WebUtil.ok(session, "WUA selection saved.");
                    break;

                case "saveProposed":
                    applySelection(request, id, user);
                    ReleaseDAO.saveFinal(id, readValues(request, "final_", true), user);
                    WebUtil.ok(session, "Final schedule saved.");
                    break;

                case "markGenerated":
                    applySelection(request, id, user);
                    ReleaseDAO.saveFinal(id, readValues(request, "final_", true), user);
                    ReleaseDAO.markGenerated(id, user);
                    WebUtil.ok(session, "Schedule marked as generated.");
                    break;

                case "reopen":
                    ReleaseDAO.reopenDraft(id, WebUtil.str(request, "reason"), user);
                    WebUtil.ok(session, "Cycle moved back to Draft. The change is recorded in the cycle history.");
                    break;

                case "confirm":
                    ReleaseDAO.confirm(id, user);
                    WebUtil.ok(session, "Cycle confirmed. The schedule is locked; record actual releases as they happen.");
                    break;

                case "finishWeek":
                case "saveActual": {
                    Long revisionId = saveActual(request, id, user);
                    WebUtil.ok(session, "Actual releases saved.");
                    if (revisionId != null) target = request.getContextPath() + "/wrd/plan-review?versionId=" + revisionId;
                    break;
                }

                case "close": {
                    Long revisionId = saveActual(request, id, user);
                    WebUtil.ok(session, "Cycle closed. Its figures are now read-only and the next cycle can be created.");
                    if (revisionId != null) target = request.getContextPath() + "/wrd/plan-review?versionId=" + revisionId;
                    break;
                }

                case "cancel":
                    ReleaseDAO.cancelCycle(id, WebUtil.str(request, "reason"), user);
                    WebUtil.ok(session, "Cycle cancelled. It no longer counts towards cumulative releases.");
                    break;

                case "reopenClosed":
                    ReleaseDAO.reopenClosed(id, WebUtil.str(request, "reason"), user);
                    WebUtil.ok(session, "Cycle reopened (Confirmed). Correct the actual release and close it again. The change is recorded.");
                    break;

                case "extendSeason": {
                    Long revisionId = ReleaseDAO.createNextSeasonExtension(id, user);
                    WebUtil.ok(session, "Next seasonal week created as a reviewable proposal.");
                    if (revisionId != null) target = request.getContextPath() + "/wrd/plan-review?versionId=" + revisionId;
                    break;
                }

                case "delete":
                    ReleaseDAO.deleteCycle(id);
                    WebUtil.ok(session, "Draft cycle deleted.");
                    target = request.getContextPath() + "/wrd/season-schedule";
                    break;

                default:
                    WebUtil.err(session, "Unknown action.");
            }

        } catch (ReleaseException e) {
            WebUtil.err(session, e.getMessage());
        } catch (NumberFormatException | DateTimeParseException e) {
            WebUtil.err(session, "Please enter valid numbers (and dates). Nothing was saved.");
        } catch (SQLException e) {
            e.printStackTrace();
            WebUtil.err(session, "The change could not be saved because of a system problem. Nothing was changed; please try again.");
        }

        response.sendRedirect(target);
    }

    /** Reads inputs named prefix + entryId. Blank = 0 when {@code blankIsZero}, otherwise null (cleared). */
    private static Map<Integer, BigDecimal> readValues(HttpServletRequest request, String prefix, boolean blankIsZero) {

        Map<Integer, BigDecimal> map = new LinkedHashMap<>();

        for (Map.Entry<String, String[]> p : request.getParameterMap().entrySet()) {
            String key = p.getKey();
            if (!key.startsWith(prefix)) { continue; }

            int entryId = Integer.parseInt(key.substring(prefix.length()));
            BigDecimal v = WebUtil.dec(p.getValue()[0]);
            map.put(entryId, v == null && blankIsZero ? BigDecimal.ZERO.setScale(3) : v);
        }
        return map;
    }

    /** Ticked WUAs of the schedule form (sel_<entryId>). Does nothing when the form had no selection column. */
    private static void applySelection(HttpServletRequest request, int id, String user)
            throws SQLException, ReleaseException {
        if (!"1".equals(WebUtil.str(request, "selForm"))) { return; }
        Set<Integer> ids = new HashSet<>();
        for (String key : request.getParameterMap().keySet()) {
            if (key.startsWith("sel_")) { ids.add(Integer.parseInt(key.substring(4))); }
        }
        ReleaseDAO.saveSelection(id, ids, user);
    }

    private static Long saveActual(HttpServletRequest request, int id, String user)
            throws SQLException, ReleaseException {

        Map<Integer, BigDecimal> values = readValues(request, "actual_", false);
        Map<Integer, LocalDateTime> times = new LinkedHashMap<>();
        Map<Integer, String> notes = new LinkedHashMap<>();

        for (Map.Entry<String, String[]> p : request.getParameterMap().entrySet()) {
            String key = p.getKey();
            String v = p.getValue()[0];
            if (key.startsWith("at_")) {
                if (v != null && !v.isBlank()) {
                    times.put(Integer.parseInt(key.substring(3)), LocalDateTime.parse(v.trim()));
                }
            } else if (key.startsWith("rem_")) {
                notes.put(Integer.parseInt(key.substring(4)), v);
            }
        }
        boolean finish = "finishWeek".equals(request.getParameter("action"))
                || "close".equals(request.getParameter("action"));
        boolean hasSelectionColumn = "1".equals(request.getParameter("actualSelectionForm"));
        if (finish || hasSelectionColumn) {
            for (ReleaseDAO.Entry e : ReleaseDAO.getEntries(id)) {
                if (hasSelectionColumn && request.getParameter("actualSel_" + e.entryId) == null) {
                    values.put(e.entryId, BigDecimal.ZERO);
                } else if (finish) {
                    // Blank actual fields mean no release for that WUA this week.
                    values.putIfAbsent(e.entryId, BigDecimal.ZERO);
                }
            }
        }
        return ReleaseDAO.saveActual(id, values, times, notes, WebUtil.str(request, "reason"), user, finish);
    }
}
