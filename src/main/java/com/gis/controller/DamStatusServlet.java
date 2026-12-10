package com.gis.controller;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import com.gis.db.DamDAO;
import com.gis.db.DamDAO.Dam;
import com.gis.db.DamDAO.Observation;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * JSON for the dashboard storage panel: the latest stored observation plus the readings for the graph.
 *
 *   /dam-status                              latest reading + the last 20 readings
 *   /dam-status?period=hour&date=2026-10-29  the last reading of every hour of that day
 *   /dam-status?period=day&date=...          every day of that month
 *   /dam-status?period=month&date=...        every month of that year
 *   /dam-status?period=year                  every year
 *
 * Only stored records are returned. Any signed-in user may read it (read only).
 */
@WebServlet("/dam-status")
public class DamStatusServlet extends HttpServlet {

    /** Always with seconds: "2026-10-29 18:53:00". */
    private static final java.time.format.DateTimeFormatter TIME_FORMAT =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("username") == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try {
            // the dam that has the newest reading (normally there is just one)
            Dam dam = null;
            Observation latest = null;
            String wanted = "5110001";
            for (Dam d : DamDAO.listDams()) {
                if (!d.damId.equals(wanted)) { continue; }
                Observation o = DamDAO.latest(d.damId);
                if (dam == null || (o != null && (latest == null || o.obsTime.after(latest.obsTime)))) {
                    dam = d;
                    latest = o;
                }
            }

            PrintWriter out = response.getWriter();

            if (dam == null) {
                out.print("{\"dam\":null,\"latest\":null,\"series\":[]}");
                return;
            }

            String period = WebUtil.str(request, "period");
            if (!List.of("hour", "day", "month", "year").contains(period)) { period = "latest"; }

            LocalDate[] bounds = DamDAO.bounds(dam.damId);
            LocalDate date = null;
            String dateText = WebUtil.str(request, "date");
            if (!dateText.isEmpty()) {
                try { date = LocalDate.parse(dateText); } catch (java.time.format.DateTimeParseException ignore) { /* use default */ }
            }
            LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
            boolean clamped = false;
            if (date == null) { date = bounds[1] != null ? bounds[1] : today; }   // default: day of the newest reading
            if (date.isAfter(today)) { date = today; clamped = true; }            // observations cannot exist for a future date

            List<Observation> series = DamDAO.seriesByPeriod(dam.damId, period, date);

            StringBuilder sb = new StringBuilder();
            sb.append("{\"dam\":{\"id\":").append(str(dam.damId))
              .append(",\"name\":").append(str(dam.damName))
              .append(",\"label\":").append(str(dam.label()))
              .append(",\"liveCapacity\":").append(dam.liveCapacity.toPlainString()).append("},");

            sb.append("\"period\":").append(str(period))
              .append(",\"date\":").append(str(date.toString()))
              .append(",\"first\":").append(str(bounds[0] == null ? null : bounds[0].toString()))
              .append(",\"last\":").append(str(bounds[1] == null ? null : bounds[1].toString()))
              .append(",\"dateAdjusted\":").append(clamped)
              .append(",\"source\":").append(str(com.gis.dam.DamFeedListener.SOURCE_LABEL));

            // How old is the newest reading? A feed that has stopped must be visible, not look like current data.
            long ageMin = -1;
            if (latest != null) {
                ageMin = java.time.Duration.between(latest.obsTime.toLocalDateTime(),
                        java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata"))).toMinutes();
            }
            sb.append(",\"ageMinutes\":").append(ageMin)
              .append(",\"stale\":").append(ageMin > 60).append(',');

            sb.append("\"latest\":");
            if (latest == null) { sb.append("null"); } else { sb.append(obs(latest)); }

            sb.append(",\"series\":[");
            for (int i = 0; i < series.size(); i++) {
                if (i > 0) { sb.append(','); }
                sb.append(obs(series.get(i)));
            }
            sb.append("]}");
            out.print(sb);

        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            if (!response.isCommitted()) {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.getWriter().print("{\"error\":\"Unable to load dam data\"}");
            }
        }
    }

    private static String obs(Observation o) {
        return "{\"time\":" + str(o.obsTime.toLocalDateTime().format(TIME_FORMAT))
                + ",\"level\":" + o.level.toPlainString()
                + ",\"live\":" + o.live.toPlainString()
                + ",\"gross\":" + o.gross.toPlainString()
                + ",\"pct\":" + o.livePct.toPlainString()
                + ",\"prevLive\":" + o.prevLive.toPlainString()
                + ",\"prevPct\":" + o.prevPct.toPlainString() + "}";
    }

    private static String str(String s) {
        if (s == null) { return "null"; }
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}