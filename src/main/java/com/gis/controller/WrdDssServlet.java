package com.gis.controller;

import java.io.IOException;
import java.util.List;

import com.gis.db.DssDAO;
import com.gis.model.DssResult;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/wrd/dss")
public class WrdDssServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null ||
            session.getAttribute("username") == null ||
            !"wrd".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {

            response.sendError(
                HttpServletResponse.SC_FORBIDDEN
            );
            return;
        }

        String season = request.getParameter("season");
        String scenario = request.getParameter("scenario");
        String mode = request.getParameter("mode");

        List<DssResult> results = null;

        /*
        * Normal single-scenario analysis
        */
        if ("analysis".equalsIgnoreCase(mode) &&
            season != null &&
            !season.trim().isEmpty() &&
            scenario != null &&
            !scenario.trim().isEmpty()) {

            try {

                results = DssDAO.getAnalysisResults(
                    season,
                    scenario
                );

            } catch (Exception e) {

                e.printStackTrace();

                request.setAttribute(
                    "error",
                    "Unable to run DSS analysis."
                );
            }
        }

        /*
        * Scenario comparison
        */
        if ("compare".equalsIgnoreCase(mode) &&
            season != null &&
            !season.trim().isEmpty()) {

            try {

                request.setAttribute(
                    "normalResults",
                    DssDAO.getAnalysisResults(
                        season,
                        "Normal"
                    )
                );

                request.setAttribute(
                    "reducedResults",
                    DssDAO.getAnalysisResults(
                        season,
                        "Reduced"
                    )
                );

                request.setAttribute(
                    "droughtResults",
                    DssDAO.getAnalysisResults(
                        season,
                        "Drought"
                    )
                );

            } catch (Exception e) {

                e.printStackTrace();

                request.setAttribute(
                    "error",
                    "Unable to compare scenarios."
                );
            }
        }

        request.setAttribute("results", results);
        request.setAttribute("selectedSeason", season);
        request.setAttribute("selectedScenario", scenario);

        request.getRequestDispatcher(
            "/wrd-dss.jsp"
        ).forward(request, response);
    }
}