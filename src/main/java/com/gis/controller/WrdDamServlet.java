package com.gis.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import com.gis.db.DamDAO;
import com.gis.db.DamDAO.Dam;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** Dam data page for WRD - read only. The readings are stored automatically by the backend feed. */
@WebServlet({"/wrd/dam", "/dashboard.jsp"})
public class WrdDamServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("username") == null) {
            response.sendRedirect(request.getContextPath() + "/index.jsp?expired=1");
            return;
        }

        try {
            List<Dam> allDams = DamDAO.listDams();
            Dam dam = null;
            String wanted = "5110001";
            for (Dam d : allDams) {
                if (d.damId.equals(wanted)) { dam = d; }
            }
            if (dam != null) request.setAttribute("dams", List.of(dam));
            else request.setAttribute("dams", List.of());

            if (dam != null) {
                request.setAttribute("dam", dam);
                var latest = DamDAO.latest(dam.damId);
                request.setAttribute("latest", latest);
                String period = WebUtil.str(request, "period");
                if (!List.of("hour", "day", "month", "year").contains(period)) period = "latest";
                LocalDate date = latest == null ? LocalDate.now() : latest.obsTime.toLocalDateTime().toLocalDate();
                try { date = LocalDate.parse(WebUtil.str(request, "date")); }
                catch (DateTimeParseException ignored) { /* use the newest observation's date */ }
                request.setAttribute("trendPeriod", period);
                request.setAttribute("trendDate", date);
                request.setAttribute("series", "latest".equals(period) ? DamDAO.series(dam.damId, 30)
                        : DamDAO.seriesByPeriod(dam.damId, period, date));
                request.setAttribute("recent", DamDAO.recent(dam.damId, 30));
                request.setAttribute("obsCount", DamDAO.count(dam.damId));
            }

            request.getRequestDispatcher("/WEB-INF/views/wrd-dam.jsp").forward(request, response);

        } catch (SQLException e) {
            log("Unable to load workspace dam data", e);
            request.setAttribute("damUnavailable", true);
            request.getRequestDispatcher("/WEB-INF/views/wrd-dam.jsp").forward(request, response);
        }
    }
}